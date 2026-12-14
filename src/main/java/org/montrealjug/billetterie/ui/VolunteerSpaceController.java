// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.security.SecurityConfiguration.ADMIN_ROLE;
import static org.montrealjug.billetterie.security.SecurityConfiguration.CHECKIN_ROLE;
import static org.montrealjug.billetterie.security.SecurityConfiguration.VOLUNTEER_SPACE;
import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.montrealjug.billetterie.email.EmailTexts;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.security.RoleBasedSuccessHandler;
import org.montrealjug.billetterie.service.BookerFeedbackService;
import org.montrealjug.billetterie.service.ExpenseService;
import org.montrealjug.billetterie.service.ParticipantNoteService;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * The space of a signed-in volunteer: the event of the day (the admin board without the admin actions),
 * comments and alerts on the children, and their feedback on the event.
 */
@Controller
@RequestMapping(VOLUNTEER_SPACE)
public class VolunteerSpaceController {

    // the name shown on a note written by an admin from the volunteer space
    static final String ADMIN_AUTHOR = "Admin";

    private final VolunteerService volunteerService;
    private final ParticipantNoteService participantNoteService;
    private final ExpenseService expenseService;
    private final BookerFeedbackService bookerFeedbackService;
    private final EventVolunteersController eventVolunteersController;

    public VolunteerSpaceController(
        VolunteerService volunteerService,
        ParticipantNoteService participantNoteService,
        ExpenseService expenseService,
        BookerFeedbackService bookerFeedbackService,
        EventVolunteersController eventVolunteersController
    ) {
        this.volunteerService = volunteerService;
        this.participantNoteService = participantNoteService;
        this.expenseService = expenseService;
        this.bookerFeedbackService = bookerFeedbackService;
        this.eventVolunteersController = eventVolunteersController;
    }

    @GetMapping("")
    @Transactional(readOnly = true)
    public String eventOfTheDay(Model model, Principal principal) {
        var activeEvent = volunteerService.activeEvent();
        model.addAttribute("events", activeEvent.map(Utils::toPresentationEvent).stream().toList());
        model.addAttribute("volunteerView", true);
        // the check-in volunteers (and above) check the children in and out
        model.addAttribute("canCheckIn", canCheckIn(principal));
        // every volunteer reads the parents' feedback on the event
        model.addAttribute("parentsFeedbacks", bookerFeedbackService.feedbacksByEvent(activeEvent.stream().toList()));
        model.addAttribute("participantsTexts", EmailTexts.NONE);
        model.addAttribute("waitingListTexts", EmailTexts.NONE);
        return "events-list";
    }

    // the volunteers of each workshop of the event of the day and their feedback, read only
    @GetMapping("/workshops")
    @Transactional(readOnly = true)
    public String workshops(Model model) {
        var event = volunteerService
            .activeEvent()
            .orElseThrow(() -> new EntityNotFoundException("There is no event in progress"));
        eventVolunteersController.addWorkshopsModel(event, model);
        model.addAttribute("volunteerView", true);
        return "event-volunteers";
    }

    // « Ma participation »: the signed-in volunteer answers on their personal page (the morning and/or the afternoon,
    // their workshop, their meal), the one of the link of their emails
    @GetMapping("/participation")
    @Transactional(readOnly = true)
    public String participation(Principal principal) {
        return (
            currentVolunteer(principal)
                .map(Volunteer::getEmailSignature)
                .map(signature -> "redirect:/volunteers/" + signature)
                // an admin: the answers of the volunteers are in the Volunteers page
                .orElse("redirect:/admin/volunteers")
        );
    }

    static boolean canCheckIn(Principal principal) {
        return (
            RoleBasedSuccessHandler.hasRole(principal, ADMIN_ROLE) ||
            RoleBasedSuccessHandler.hasRole(principal, CHECKIN_ROLE)
        );
    }

    public record NoteRequest(Long participantId, String text, boolean alert) {}

    // not @Transactional: the service is, and a refused note (empty, too long) must answer 400, not fail the commit
    @PostMapping("/notes")
    @ResponseBody
    public ResponseEntity<?> addNote(@RequestBody NoteRequest noteRequest, Principal principal) {
        var event = volunteerService.activeEvent().orElse(null);
        if (event == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "There is no event in progress"));
        }
        if (noteRequest.participantId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Which child?"));
        }
        var author = currentVolunteer(principal);
        try {
            var note = participantNoteService.add(
                event,
                noteRequest.participantId(),
                author.orElse(null),
                author.map(Volunteer::getFullName).orElse(ADMIN_AUTHOR),
                noteRequest.text(),
                noteRequest.alert()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(NoteView.of(note));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/feedback/{eventId}")
    @Transactional(readOnly = true)
    public String feedbackForm(
        @PathVariable long eventId,
        @RequestParam(required = false) Boolean saved,
        Principal principal,
        Model model
    ) {
        var event = volunteerService.event(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
        var volunteer = currentVolunteer(principal);
        if (volunteer.isEmpty()) {
            // an admin: the feedback of the volunteers is on the workshops page
            return "redirect:/admin/events/" + eventId + "/volunteers";
        }
        model.addAttribute("event", event);
        if (!volunteerService.canGiveFeedback(volunteer.get(), event)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the volunteers of the event give a feedback");
        }
        model.addAttribute("participation", volunteerService.findParticipation(volunteer.get(), event).orElse(null));
        model.addAttribute("saved", Boolean.TRUE.equals(saved));
        return "volunteer-feedback";
    }

    // not @Transactional, like `addNote`: an invalid feedback goes back to the form
    @PostMapping("/feedback/{eventId}")
    public String saveFeedback(
        @PathVariable long eventId,
        @RequestParam int rating,
        @RequestParam(required = false) String comment,
        Principal principal
    ) {
        var event = volunteerService.event(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
        var volunteer = currentVolunteer(principal).orElseThrow(() ->
            new EntityNotFoundException("Only a volunteer can give a feedback")
        );
        if (!volunteerService.canGiveFeedback(volunteer, event)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the volunteers of the event give a feedback");
        }
        try {
            volunteerService.saveFeedback(volunteer, event, rating, comment);
        } catch (IllegalArgumentException e) {
            return "redirect:" + VOLUNTEER_SPACE + "/feedback/" + eventId;
        }
        return "redirect:" + VOLUNTEER_SPACE + "/feedback/" + eventId + "?saved=true";
    }

    // the expenses of the volunteer: the form to send a receipt, and the receipts already sent with their status
    @GetMapping("/expenses")
    @Transactional(readOnly = true)
    public String expenses(@RequestParam(required = false) Boolean sent, Principal principal, Model model) {
        var volunteer = currentVolunteer(principal);
        if (volunteer.isEmpty()) {
            // an admin: the receipts are reviewed from the volunteers' list
            return "redirect:/admin/volunteers?pendingReceiptsOnly=true";
        }
        fillExpensesPage(model, volunteer.get(), Boolean.TRUE.equals(sent), null);
        return "volunteer-expenses";
    }

    // not @Transactional, like `addNote`: a refused receipt goes back to the form with its message
    @PostMapping("/expenses")
    public String sendExpense(
        @RequestParam(required = false) BigDecimal amount,
        @RequestParam(required = false) String description,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate purchaseDate,
        @RequestParam(required = false) Long eventId,
        @RequestParam(required = false) MultipartFile file,
        Principal principal,
        Model model,
        HttpServletRequest request,
        HttpServletResponse response
    ) throws IOException {
        var volunteer = currentVolunteer(principal).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a volunteer sends their expenses")
        );
        try {
            var content = file == null || file.isEmpty() ? null : file.getBytes();
            expenseService.submit(
                volunteer,
                new ExpenseService.Submission(amount, description, purchaseDate, eventId, content),
                retrieveBaseUrl(request)
            );
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            fillExpensesPage(model, volunteer, false, e.getMessage());
            return "volunteer-expenses";
        } catch (IllegalStateException e) {
            // the receipt could not be emailed: nothing was saved
            response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
            fillExpensesPage(
                model,
                volunteer,
                false,
                "Le reçu n'a pas pu être envoyé, réessayez dans quelques minutes. / The receipt could not be sent, please try again in a few minutes."
            );
            return "volunteer-expenses";
        }
        return "redirect:" + VOLUNTEER_SPACE + "/expenses?sent=true";
    }

    private void fillExpensesPage(Model model, Volunteer volunteer, boolean sent, String error) {
        model.addAttribute("receipts", expenseService.receiptsOf(volunteer.getId()));
        model.addAttribute("events", expenseService.recentEvents());
        model.addAttribute("activeEventId", volunteerService.activeEvent().map(Event::getId).orElse(null));
        model.addAttribute("sent", sent);
        model.addAttribute("error", error);
        model.addAttribute("maxFileBytes", ExpenseService.MAX_FILE_BYTES);
        model.addAttribute("receiptsEmail", expenseService.receiptsEmail());
    }

    // empty for an admin browsing the volunteer space; a volunteer who can't sign in anymore (deleted, no
    // username) is refused, even if their session was not ended yet
    private Optional<Volunteer> currentVolunteer(Principal principal) {
        if (RoleBasedSuccessHandler.hasRole(principal, ADMIN_ROLE)) {
            return Optional.empty();
        }
        return Optional.of(
            volunteerService
                .volunteerByUsername(principal.getName())
                .filter(Volunteer::canSignIn)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Unknown volunteer"))
        );
    }
}
