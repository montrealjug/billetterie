// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// the personal page of a volunteer, reached with their signed link (no password, like the bookers):
// they answer if they come to the active event and choose their meal
@Controller
@RequestMapping("/volunteers/{signature}")
public class VolunteerPageController {

    private final VolunteerService volunteerService;

    public VolunteerPageController(VolunteerService volunteerService) {
        this.volunteerService = volunteerService;
    }

    @GetMapping("")
    public String page(@PathVariable String signature, @RequestParam(required = false) Boolean saved, Model model) {
        var volunteer = volunteer(signature);
        var event = volunteerService.activeEvent().orElse(null);
        model.addAttribute("volunteer", volunteer);
        model.addAttribute("event", event);
        model.addAttribute(
            "participation",
            event == null ? null : volunteerService.findParticipation(volunteer, event).orElse(null)
        );
        model.addAttribute("mealOptions", event == null ? java.util.List.of() : volunteerService.mealOptions(event));
        model.addAttribute("saved", Boolean.TRUE.equals(saved));
        return "volunteer-page";
    }

    @PostMapping("/participation")
    public String participation(@PathVariable String signature, @RequestParam boolean attending) {
        var volunteer = volunteer(signature);
        volunteerService.activeEvent().ifPresent(event -> volunteerService.answer(volunteer, event, attending));
        return "redirect:/volunteers/" + signature + "?saved=true";
    }

    @PostMapping("/meal")
    public String meal(@PathVariable String signature, @RequestParam long mealOptionId) {
        var volunteer = volunteer(signature);
        try {
            volunteerService
                .activeEvent()
                .ifPresent(event -> volunteerService.chooseMeal(volunteer, event, mealOptionId));
        } catch (IllegalArgumentException e) {
            // an option of another event
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return "redirect:/volunteers/" + signature + "?saved=true";
    }

    @PostMapping("/diet")
    public String diet(
        @PathVariable String signature,
        @RequestParam(defaultValue = "NONE") Volunteer.Diet diet,
        @RequestParam(required = false) java.util.Set<Volunteer.Allergy> allergies,
        @RequestParam(required = false) String dietNotes
    ) {
        try {
            volunteerService.updateDiet(volunteer(signature), diet, allergies, dietNotes);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return "redirect:/volunteers/" + signature + "?saved=true";
    }

    private Volunteer volunteer(String signature) {
        return volunteerService
            .volunteerBySignature(signature)
            .orElseThrow(() -> new EntityNotFoundException("Volunteer not found"));
    }
}
