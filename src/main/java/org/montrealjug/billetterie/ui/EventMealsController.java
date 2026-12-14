// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.MealOption;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerParticipation;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// meal options offered to the volunteers of an event, and their choices
@Controller
@RequestMapping("/admin/events/{eventId}/meals")
public class EventMealsController {

    private final EventRepository eventRepository;
    private final VolunteerService volunteerService;

    public EventMealsController(EventRepository eventRepository, VolunteerService volunteerService) {
        this.eventRepository = eventRepository;
        this.volunteerService = volunteerService;
    }

    // a meal option with the attending volunteers who chose it
    public record MealGroup(MealOption option, List<Volunteer> volunteers) {}

    @GetMapping("")
    public String meals(@PathVariable long eventId, Model model) {
        var event = event(eventId);
        var options = volunteerService.mealOptions(event);
        var participations = new ArrayList<>(volunteerService.participations(event));
        participations.sort(
            Comparator.comparing(
                (VolunteerParticipation p) -> p.getVolunteer().getLastName(),
                String.CASE_INSENSITIVE_ORDER
            ).thenComparing(p -> p.getVolunteer().getFirstName(), String.CASE_INSENSITIVE_ORDER)
        );
        var attending = participations
            .stream()
            .filter(p -> Boolean.TRUE.equals(p.getAttending()))
            .toList();

        Map<Long, MealGroup> groups = new LinkedHashMap<>();
        options.forEach(option -> groups.put(option.getId(), new MealGroup(option, new ArrayList<>())));
        var withoutMeal = new ArrayList<Volunteer>();
        attending.forEach(p -> {
            if (p.getMealOption() != null && groups.containsKey(p.getMealOption().getId())) {
                groups.get(p.getMealOption().getId()).volunteers().add(p.getVolunteer());
            } else {
                withoutMeal.add(p.getVolunteer());
            }
        });

        model.addAttribute("event", event);
        model.addAttribute("options", options);
        model.addAttribute("groups", List.copyOf(groups.values()));
        model.addAttribute("withoutMeal", withoutMeal);
        model.addAttribute("participations", participations);
        model.addAttribute("attendingCount", attending.size());
        return "event-meals";
    }

    // one option per line
    @PostMapping("")
    public String addOptions(@PathVariable long eventId, @RequestParam String labels) {
        var event = event(eventId);
        labels
            .lines()
            .map(String::strip)
            .filter(label -> !label.isEmpty())
            .forEach(label -> volunteerService.addMealOption(event, label));
        return redirect(eventId);
    }

    @PostMapping("/{optionId}")
    public String rename(
        @PathVariable long eventId,
        @PathVariable long optionId,
        @RequestParam String label,
        RedirectAttributes redirectAttributes
    ) {
        try {
            volunteerService.renameMealOption(event(eventId), optionId, label);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return redirect(eventId);
    }

    @PostMapping("/{optionId}/delete")
    public String delete(@PathVariable long eventId, @PathVariable long optionId) {
        volunteerService.deleteMealOption(event(eventId), optionId);
        return redirect(eventId);
    }

    private Event event(long eventId) {
        return eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
    }

    private static String redirect(long eventId) {
        return "redirect:/admin/events/" + eventId + "/meals";
    }
}
