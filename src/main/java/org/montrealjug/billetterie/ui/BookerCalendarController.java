// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.toPresentationActivityParticipants;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.montrealjug.billetterie.email.CalendarLinks;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The .ics file of a family for an event (Apple Calendar and the other calendars), linked from the confirmation
 * email; authorized by the signed personal link, like the page of the registrations.
 */
@Controller
public class BookerCalendarController {

    private final BookerRepository bookerRepository;
    private final EventRepository eventRepository;
    private final ActivityParticipantRepository activityParticipantRepository;

    public BookerCalendarController(
        BookerRepository bookerRepository,
        EventRepository eventRepository,
        ActivityParticipantRepository activityParticipantRepository
    ) {
        this.bookerRepository = bookerRepository;
        this.eventRepository = eventRepository;
        this.activityParticipantRepository = activityParticipantRepository;
    }

    @GetMapping("/bookings/{signature}/calendar/{eventId}.ics")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> calendar(
        @PathVariable String signature,
        @PathVariable long eventId,
        HttpServletRequest request
    ) {
        var booker = bookerRepository
            .findByEmailSignature(signature)
            .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
        var event = eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
        var participants = toPresentationActivityParticipants(
            activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(eventId, booker.getEmail())
        );
        var entry = CalendarLinks.entry(event, participants, retrieveBaseUrl(request) + "/bookings/" + signature);
        if (entry == null) {
            // no child at this event (anymore)
            throw new EntityNotFoundException("No registration at this event");
        }
        var ics = CalendarLinks.ics(entry, CalendarLinks.uid(event, booker), Instant.now());
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "calendar", StandardCharsets.UTF_8))
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment()
                    .filename("devoxx4kids-" + eventId + ".ics")
                    .build()
                    .toString()
            )
            .body(ics.getBytes(StandardCharsets.UTF_8));
    }
}
