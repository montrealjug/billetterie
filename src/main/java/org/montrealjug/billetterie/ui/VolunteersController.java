// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.isBlank;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerParticipation;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.service.ExpenseService;
import org.montrealjug.billetterie.service.VolunteerAccountService;
import org.montrealjug.billetterie.service.VolunteerCsvParser;
import org.montrealjug.billetterie.service.VolunteerForm;
import org.montrealjug.billetterie.service.VolunteerService;
import org.montrealjug.billetterie.service.VolunteerService.Audience;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/volunteers")
public class VolunteersController {

    private final VolunteerService volunteerService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final VolunteerAccountService accountService;
    private final ExpenseService expenseService;

    public VolunteersController(
        VolunteerService volunteerService,
        EmailService emailService,
        EmailTemplateService emailTemplateService,
        VolunteerAccountService accountService,
        ExpenseService expenseService
    ) {
        this.volunteerService = volunteerService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
        this.accountService = accountService;
        this.expenseService = expenseService;
    }

    // one row of the list: the volunteer, their participation to the active event (if any), past check-ins
    public record VolunteerRow(Volunteer volunteer, VolunteerParticipation participation, long checkedInEvents) {
        public boolean isCheckedIn() {
            return participation != null && participation.getCheckInTime() != null;
        }

        public Boolean attending() {
            return participation == null ? null : participation.getAttending();
        }

        // coming to the active event, or checked in to it
        public boolean isInActiveEvent() {
            return participation != null && participation.isComing();
        }

        // the part of the list, with an active event: 0 coming (or checked in), 1 no answer yet, 2 not coming
        public int part() {
            if (isInActiveEvent()) {
                return 0;
            }
            return Boolean.FALSE.equals(attending()) ? 2 : 1;
        }
    }

    @GetMapping("")
    public String volunteers(
        @RequestParam(defaultValue = "false") boolean pendingReceiptsOnly,
        Model model,
        HttpServletRequest request
    ) {
        var activeEvent = volunteerService.activeEvent().orElse(null);
        Map<Long, VolunteerParticipation> participations =
            activeEvent == null ? Map.of() : volunteerService.participationsByVolunteer(activeEvent);
        var counts = volunteerService.checkedInEventCounts();
        var receiptsToHandle = expenseService.toHandleByVolunteer();
        var rows = volunteerService
            .volunteers()
            .stream()
            .filter(volunteer -> !pendingReceiptsOnly || receiptsToHandle.containsKey(volunteer.getId()))
            .map(volunteer ->
                new VolunteerRow(
                    volunteer,
                    participations.get(volunteer.getId()),
                    counts.getOrDefault(volunteer.getId(), 0L)
                )
            )
            // the volunteers who accepted the active event first (coming or checked in), then the ones who did not
            // answer, then the ones who said no; each part in the alphabetical order of the list (last name, first name)
            .sorted(java.util.Comparator.comparingInt(VolunteerRow::part))
            .toList();
        model.addAttribute("rows", rows);
        model.addAttribute("receiptsToHandle", receiptsToHandle);
        model.addAttribute("pendingReceiptsOnly", pendingReceiptsOnly);
        model.addAttribute("activeEvent", activeEvent);
        model.addAttribute("mealOptions", activeEvent == null ? List.of() : volunteerService.mealOptions(activeEvent));
        model.addAttribute("baseUrl", retrieveBaseUrl(request));
        // default message of each "contact" button, editable in the popup: ready to send, with the active event's values
        var eventVariables = Email.eventVariables(activeEvent);
        model.addAttribute(
            "allTexts",
            emailTemplateService.effective(EmailType.VOLUNTEER_ALL).withVariables(eventVariables)
        );
        model.addAttribute(
            "checkedInTexts",
            emailTemplateService.effective(EmailType.VOLUNTEER_CHECKED_IN).withVariables(eventVariables)
        );
        return "volunteers-list";
    }

    @GetMapping("/add")
    public String addForm(Model model) {
        model.addAttribute("volunteer", null);
        model.addAttribute("errorMessage", null);
        return "volunteers-create-update";
    }

    @GetMapping("/{id}")
    public String editForm(@PathVariable long id, Model model) {
        model.addAttribute("volunteer", volunteerService.volunteer(id));
        model.addAttribute("errorMessage", null);
        return "volunteers-create-update";
    }

    @PostMapping({ "", "/{id}" })
    public String save(
        @PathVariable(required = false) Long id,
        @RequestParam String firstName,
        @RequestParam String lastName,
        @RequestParam(required = false) String email,
        @RequestParam(defaultValue = "NONE") Volunteer.Diet diet,
        @RequestParam(required = false) Set<Volunteer.Allergy> allergies,
        @RequestParam(required = false) String dietNotes,
        @RequestParam(required = false) String username,
        @RequestParam(required = false) String password,
        @RequestParam(required = false) WorkshopType defaultWorkshopType,
        Model model
    ) {
        var form = new VolunteerForm(
            firstName,
            lastName,
            email,
            diet,
            allergies,
            dietNotes,
            username,
            password,
            defaultWorkshopType
        );
        try {
            volunteerService.save(id, form);
            return "redirect:/admin/volunteers";
        } catch (IllegalArgumentException e) {
            // re-display the form with what was typed (never the password)
            var typed = new Volunteer();
            typed.setId(id);
            typed.setFirstName(firstName);
            typed.setLastName(lastName);
            typed.setEmail(email);
            typed.setDiet(diet);
            typed.setAllergies(allergies);
            typed.setDietNotes(dietNotes);
            typed.setUsername(username);
            typed.setDefaultWorkshopType(defaultWorkshopType);
            if (id != null) {
                typed.setPasswordHash(volunteerService.volunteer(id).getPasswordHash());
            }
            model.addAttribute("volunteer", typed);
            model.addAttribute("errorMessage", e.getMessage());
            return "volunteers-create-update";
        }
    }

    // a spreadsheet export: one column with the full name, optionally a second one with the email
    @PostMapping("/import")
    public String importCsv(
        @RequestParam(required = false) MultipartFile file,
        @RequestParam(required = false) String text,
        @RequestParam(defaultValue = "LAST_NAME_FIRST") VolunteerCsvParser.NameOrder nameOrder,
        RedirectAttributes redirectAttributes
    ) throws IOException {
        var content = file != null && !file.isEmpty() ? VolunteerCsvParser.decode(file.getBytes()) : text;
        var rows = VolunteerCsvParser.parse(content, nameOrder);
        if (rows.isEmpty()) {
            redirectAttributes.addFlashAttribute("importMessage", "No volunteer found in the file.");
            return "redirect:/admin/volunteers";
        }
        var result = volunteerService.importVolunteers(rows);
        var message = new StringBuilder(result.created().size() + " volunteer(s) added.");
        if (!result.skipped().isEmpty()) {
            message
                .append(" Skipped (already known or invalid): ")
                .append(String.join(", ", result.skipped()))
                .append('.');
        }
        redirectAttributes.addFlashAttribute("importMessage", message.toString());
        return "redirect:/admin/volunteers";
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        volunteerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record CheckInRequest(boolean checked) {}

    @PutMapping("/{id}/checkin")
    public ResponseEntity<?> checkIn(@PathVariable long id, @RequestBody CheckInRequest checkInRequest) {
        try {
            volunteerService.checkIn(id, checkInRequest.checked());
            return ResponseEntity.ok(Map.of("checked", checkInRequest.checked()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
    }

    // null: no meal
    public record MealRequest(Long mealOptionId) {}

    @PutMapping("/{id}/meal")
    public ResponseEntity<?> meal(@PathVariable long id, @RequestBody MealRequest mealRequest) {
        try {
            var participation = volunteerService.setMeal(id, mealRequest.mealOptionId());
            var meal = participation.getMealOption();
            return ResponseEntity.ok(Map.of("meal", meal == null ? "" : meal.getLabel()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // null: no default workshop
    public record WorkshopRequest(WorkshopType workshopType) {}

    // the default workshop of the volunteer, for every event (the workshop of one event is on its workshops page)
    @PutMapping("/{id}/default-workshop")
    public ResponseEntity<?> defaultWorkshop(@PathVariable long id, @RequestBody WorkshopRequest workshopRequest) {
        var workshop = volunteerService.setDefaultWorkshop(id, workshopRequest.workshopType()).getDefaultWorkshopType();
        return ResponseEntity.ok(Map.of("workshop", workshop == null ? "" : workshop.label()));
    }

    public record RoleRequest(org.montrealjug.billetterie.entity.VolunteerRole role) {}

    // what the volunteer can do (see `VolunteerRole`); their sessions end, to sign in again with their new rights
    @PutMapping("/{id}/role")
    public ResponseEntity<?> role(@PathVariable long id, @RequestBody RoleRequest roleRequest) {
        if (roleRequest.role() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Which role?"));
        }
        var volunteer = volunteerService.setRole(id, roleRequest.role());
        return ResponseEntity.ok(Map.of("role", volunteer.getRole().name()));
    }

    // emails the volunteer a link to create their account (their password; the username is their email address)
    @PostMapping("/{id}/invite")
    @ResponseBody
    public ResponseEntity<?> invite(@PathVariable long id, HttpServletRequest request) {
        VolunteerAccountService.Invitation invitation;
        try {
            invitation = accountService.invite(id);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
        var volunteer = invitation.volunteer();
        var texts = emailTemplateService.effective(EmailType.VOLUNTEER_INVITATION);
        emailService.sendEmail(
            Email.volunteerMessage(
                EmailType.VOLUNTEER_INVITATION,
                volunteer,
                null,
                texts.subject(),
                texts.body(),
                retrieveBaseUrl(request),
                invitation.linkPath(),
                Map.of("username", volunteer.getEmail())
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("email", volunteer.getEmail()));
    }

    public record SendEmailRequest(@NotNull Audience audience, String subject, String body, Boolean throttled) {}

    @PostMapping("/send-email")
    public ResponseEntity<?> sendEmail(@RequestBody SendEmailRequest sendEmailRequest, HttpServletRequest request) {
        if (
            sendEmailRequest.audience() == null ||
            isBlank(sendEmailRequest.subject()) ||
            isBlank(sendEmailRequest.body())
        ) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var activeEvent = volunteerService.activeEvent().orElse(null);
        if (sendEmailRequest.audience() == Audience.CHECKED_IN && activeEvent == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "There is no active event"));
        }
        var type =
            sendEmailRequest.audience() == Audience.ALL ? EmailType.VOLUNTEER_ALL : EmailType.VOLUNTEER_CHECKED_IN;
        var baseUrl = retrieveBaseUrl(request);
        List<Email> emails = volunteerService
            .recipients(sendEmailRequest.audience())
            .stream()
            .map(volunteer ->
                Email.volunteerMessage(
                    type,
                    volunteer,
                    activeEvent,
                    sendEmailRequest.subject(),
                    sendEmailRequest.body(),
                    baseUrl
                )
            )
            .toList();
        emailService.sendEmails(emails, null, Boolean.TRUE.equals(sendEmailRequest.throttled()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }
}
