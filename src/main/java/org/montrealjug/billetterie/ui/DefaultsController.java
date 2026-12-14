// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.LocalTime;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.DefaultWorkshopService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

// the default workshops (Events › Defaults): every new event gets them, on its date
@Controller
@RequestMapping("/admin/defaults")
public class DefaultsController {

    private final DefaultWorkshopService defaultWorkshopService;
    private final EventRepository eventRepository;

    public DefaultsController(DefaultWorkshopService defaultWorkshopService, EventRepository eventRepository) {
        this.defaultWorkshopService = defaultWorkshopService;
        this.eventRepository = eventRepository;
    }

    @GetMapping("")
    @Transactional(readOnly = true)
    public String defaults(Model model) {
        model.addAttribute("workshops", defaultWorkshopService.defaults());
        // to start from the workshops of the last event
        model.addAttribute(
            "latestEvent",
            eventRepository
                .findAllByOrderByDateDescIdDesc()
                .stream()
                .filter(event -> !event.getActivities().isEmpty())
                .findFirst()
                .map(Utils::toPresentationEvent)
                .orElse(null)
        );
        return "defaults";
    }

    @GetMapping("/new")
    public String newWorkshop(Model model) {
        return "default-workshop";
    }

    @GetMapping("/{id}")
    public String workshop(@PathVariable long id, Model model) {
        model.addAttribute("workshop", defaultWorkshopService.find(id));
        return "default-workshop";
    }

    @PostMapping("")
    public String create(
        @RequestParam(required = false) String titleFr,
        @RequestParam(required = false) String titleEn,
        @RequestParam(required = false) String descriptionFr,
        @RequestParam(required = false) String descriptionEn,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time,
        @RequestParam(required = false) Integer maxParticipants,
        @RequestParam(required = false) Integer maxWaitingQueue,
        @RequestParam(required = false) WorkshopType workshopType,
        @RequestParam(required = false) Integer minVolunteers,
        @RequestParam(required = false) String imageUrl,
        @RequestParam(required = false) Integer minAge,
        @RequestParam(required = false) Integer maxAge,
        Model model
    ) {
        var form = new DefaultWorkshopService.Form(
            titleFr,
            titleEn,
            descriptionFr,
            descriptionEn,
            time,
            maxParticipants,
            maxWaitingQueue,
            workshopType,
            minVolunteers,
            imageUrl,
            minAge,
            maxAge
        );
        return save(null, form, model);
    }

    @PostMapping("/{id}")
    public String update(
        @PathVariable long id,
        @RequestParam(required = false) String titleFr,
        @RequestParam(required = false) String titleEn,
        @RequestParam(required = false) String descriptionFr,
        @RequestParam(required = false) String descriptionEn,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time,
        @RequestParam(required = false) Integer maxParticipants,
        @RequestParam(required = false) Integer maxWaitingQueue,
        @RequestParam(required = false) WorkshopType workshopType,
        @RequestParam(required = false) Integer minVolunteers,
        @RequestParam(required = false) String imageUrl,
        @RequestParam(required = false) Integer minAge,
        @RequestParam(required = false) Integer maxAge,
        Model model
    ) {
        var form = new DefaultWorkshopService.Form(
            titleFr,
            titleEn,
            descriptionFr,
            descriptionEn,
            time,
            maxParticipants,
            maxWaitingQueue,
            workshopType,
            minVolunteers,
            imageUrl,
            minAge,
            maxAge
        );
        return save(id, form, model);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id) {
        defaultWorkshopService.delete(id);
        return "redirect:/admin/defaults";
    }

    // the workshops of an event become defaults
    @PostMapping("/copy-from/{eventId}")
    public String copyFrom(@PathVariable long eventId) {
        var event = eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
        defaultWorkshopService.copyFrom(event);
        return "redirect:/admin/defaults";
    }

    // an invalid form comes back with what was typed and the reason
    private String save(Long id, DefaultWorkshopService.Form form, Model model) {
        try {
            defaultWorkshopService.save(id, form);
        } catch (IllegalArgumentException e) {
            model.addAttribute("form", form);
            model.addAttribute("workshopId", id);
            model.addAttribute("errorMessage", e.getMessage());
            return "default-workshop";
        }
        return "redirect:/admin/defaults";
    }
}
