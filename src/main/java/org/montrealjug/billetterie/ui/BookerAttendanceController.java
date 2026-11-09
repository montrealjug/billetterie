// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.Utils.toPresentationActivityParticipants;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * A parent confirms that their children come to an event (the email « Confirm presence », a few days before):
 * opened with their signed personal link; the admins see a green check next to the confirmed children.
 */
@Controller
public class BookerAttendanceController {

    private final BookerRepository bookerRepository;
    private final EventRepository eventRepository;
    private final ActivityParticipantRepository activityParticipantRepository;

    public BookerAttendanceController(
        BookerRepository bookerRepository,
        EventRepository eventRepository,
        ActivityParticipantRepository activityParticipantRepository
    ) {
        this.bookerRepository = bookerRepository;
        this.eventRepository = eventRepository;
        this.activityParticipantRepository = activityParticipantRepository;
    }

    // only displays the page: links in emails can be opened by mail scanners
    @GetMapping("/bookings/{signature}/attendance/{eventId}")
    @Transactional(readOnly = true)
    public String attendance(
        @PathVariable String signature,
        @PathVariable long eventId,
        @RequestParam(required = false) Boolean confirmed,
        @RequestParam(required = false) Boolean missing,
        Model model,
        HttpServletResponse response
    ) {
        var booker = booker(signature);
        var event = event(eventId);
        var registrations = registrations(booker, event);
        model.addAttribute("event", event);
        model.addAttribute("signature", signature);
        model.addAttribute(
            "children",
            toPresentationActivityParticipants(registrations)
                .stream()
                .sorted(
                    Comparator.comparing(
                        registration -> registration.presentationActivity().time(),
                        Comparator.nullsLast(Comparator.naturalOrder())
                    )
                )
                .toList()
        );
        // the latest confirmation of the family, if any (only the children with a seat are confirmed)
        model.addAttribute(
            "confirmedTime",
            seated(registrations)
                .stream()
                .map(ActivityParticipant::getConfirmationTime)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null)
        );
        model.addAttribute("justConfirmed", Boolean.TRUE.equals(confirmed));
        model.addAttribute("missing", Boolean.TRUE.equals(missing));
        if (registrations.isEmpty()) {
            // no child at this event (anymore): a page that says so, no button
            response.setStatus(HttpStatus.FORBIDDEN.value());
        }
        return "booker-attendance";
    }

    // `children`: the checked children; every child with a seat must be checked (the waiting list is not confirmed)
    @PostMapping("/bookings/{signature}/attendance/{eventId}")
    @Transactional
    public String confirm(
        @PathVariable String signature,
        @PathVariable long eventId,
        @RequestParam(name = "children", required = false) List<Long> children
    ) {
        var booker = booker(signature);
        var event = event(eventId);
        var page = "redirect:/bookings/" + signature + "/attendance/" + eventId;
        var seated = seated(registrations(booker, event));
        if (seated.isEmpty()) {
            return page;
        }
        var checked = children == null ? List.<Long>of() : children;
        if (!seated.stream().allMatch(registration -> checked.contains(registration.getParticipant().getId()))) {
            return page + "?missing=true";
        }
        var now = Instant.now();
        seated.forEach(registration -> registration.setConfirmationTime(now));
        activityParticipantRepository.saveAll(seated);
        return page + "?confirmed=true";
    }

    // the registrations with a seat (not on a waiting list)
    static List<ActivityParticipant> seated(List<ActivityParticipant> registrations) {
        return registrations
            .stream()
            .filter(registration ->
                registration
                    .getActivity()
                    .getNonWaitingParticipants()
                    .stream()
                    .anyMatch(other -> other.getParticipant().getId() == registration.getParticipant().getId())
            )
            .toList();
    }

    private List<ActivityParticipant> registrations(Booker booker, Event event) {
        return activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
            event.getId(),
            booker.getEmail()
        );
    }

    private Booker booker(String signature) {
        return bookerRepository
            .findByEmailSignature(signature)
            .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
    }

    private Event event(long eventId) {
        return eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
    }
}
