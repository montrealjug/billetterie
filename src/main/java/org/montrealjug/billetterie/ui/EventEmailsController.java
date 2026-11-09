// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.isBlank;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.Hibernate;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.BookerFeedbackService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

// emails written by an admin to the parents of an event: all the participants, the waiting list, the ones who came
// (feedback), or one parent
@RestController
@RequestMapping("/admin/events/{eventId}")
public class EventEmailsController {

    public enum Audience {
        // parents of the children with a seat
        PARTICIPANTS,
        // parents of the children on a waiting list
        WAITING_LIST,
        // parents of the children who came (checked in), but the blacklisted ones: asked for their feedback
        CHECKED_IN,
        // parents of the children with a seat whose presence is not confirmed yet: asked to confirm it
        ATTENDANCE,
    }

    private final EventRepository eventRepository;
    private final BookerRepository bookerRepository;
    private final EmailService emailService;

    public EventEmailsController(
        EventRepository eventRepository,
        BookerRepository bookerRepository,
        EmailService emailService
    ) {
        this.eventRepository = eventRepository;
        this.bookerRepository = bookerRepository;
        this.emailService = emailService;
    }

    // `throttled`: sent gradually (see `EmailService.sendEmails`)
    public record SendEmailRequest(Audience audience, String subject, String body, Boolean throttled) {}

    @PostMapping("/send-email")
    @Transactional(readOnly = true)
    public ResponseEntity<?> sendEmail(
        @PathVariable long eventId,
        @RequestBody SendEmailRequest sendEmailRequest,
        HttpServletRequest request
    ) {
        if (
            sendEmailRequest.audience() == null ||
            isBlank(sendEmailRequest.subject()) ||
            isBlank(sendEmailRequest.body())
        ) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var event = event(eventId);
        var type = switch (sendEmailRequest.audience()) {
            case PARTICIPANTS -> EmailType.BOOKER_PARTICIPANTS;
            case WAITING_LIST -> EmailType.BOOKER_WAITING_LIST;
            case CHECKED_IN -> EmailType.BOOKER_FEEDBACK;
            case ATTENDANCE -> EmailType.BOOKER_ATTENDANCE;
        };
        var baseUrl = retrieveBaseUrl(request);
        List<Email> emails = recipients(event, sendEmailRequest.audience())
            .stream()
            .map(booker ->
                Email.bookerMessage(type, booker, event, sendEmailRequest.subject(), sendEmailRequest.body(), baseUrl)
            )
            .toList();
        emailService.sendEmails(emails, null, Boolean.TRUE.equals(sendEmailRequest.throttled()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }

    public record DirectEmailRequest(String bookerEmail, String subject, String body) {}

    // a free message to one parent, no template
    @PostMapping("/email-booker")
    @Transactional(readOnly = true)
    public ResponseEntity<?> emailBooker(
        @PathVariable long eventId,
        @RequestBody DirectEmailRequest directEmailRequest,
        HttpServletRequest request
    ) {
        if (isBlank(directEmailRequest.subject()) || isBlank(directEmailRequest.body())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var event = event(eventId);
        var booker = bookerRepository
            .findById(directEmailRequest.bookerEmail())
            .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
        emailService.sendEmail(
            Email.bookerMessage(
                EmailType.BOOKER_DIRECT,
                booker,
                event,
                directEmailRequest.subject(),
                directEmailRequest.body(),
                retrieveBaseUrl(request)
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", 1));
    }

    // one email per parent, even with several children in the list
    static List<Booker> recipients(Event event, Audience audience) {
        if (audience == Audience.CHECKED_IN) {
            return BookerFeedbackService.recipients(event);
        }
        Map<String, Booker> bookers = new LinkedHashMap<>();
        event
            .getActivities()
            .stream()
            .flatMap(activity ->
                (audience == Audience.WAITING_LIST
                    ? activity.getWaitingParticipants()
                    : activity.getNonWaitingParticipants()
                ).stream()
            )
            // asked to confirm only once: a new sending reaches the parents who did not answer yet
            .filter(registration -> audience != Audience.ATTENDANCE || registration.getConfirmationTime() == null)
            .map(ActivityParticipant::getParticipant)
            .forEach(participant -> bookers.putIfAbsent(participant.getBooker().getEmail(), participant.getBooker()));
        // the emails are written asynchronously, after this transaction: load the (lazy) bookers now
        bookers.values().forEach(Hibernate::initialize);
        return List.copyOf(bookers.values());
    }

    private Event event(long eventId) {
        return eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
    }
}
