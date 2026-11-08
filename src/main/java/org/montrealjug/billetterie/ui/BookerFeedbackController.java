// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.OptionalDouble;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.BookerFeedback;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.BookerFeedbackService;
import org.montrealjug.billetterie.service.BookerFeedbackService.CheckedInChild;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The parents' feedback on an event: the form, opened with the personal link of the parent (only the parents of a
 * child who came, checked in, can answer), and the answers for the admins.
 */
@Controller
public class BookerFeedbackController {

    private final BookerRepository bookerRepository;
    private final EventRepository eventRepository;
    private final BookerFeedbackService bookerFeedbackService;

    public BookerFeedbackController(
        BookerRepository bookerRepository,
        EventRepository eventRepository,
        BookerFeedbackService bookerFeedbackService
    ) {
        this.bookerRepository = bookerRepository;
        this.eventRepository = eventRepository;
        this.bookerFeedbackService = bookerFeedbackService;
    }

    // only displays the form: links in emails can be opened by mail scanners
    @GetMapping("/bookings/{signature}/feedback/{eventId}")
    @Transactional(readOnly = true)
    public String feedbackForm(
        @PathVariable String signature,
        @PathVariable long eventId,
        @RequestParam(required = false) Boolean saved,
        @RequestParam(required = false) Boolean invalid,
        Model model,
        HttpServletResponse response
    ) {
        var booker = booker(signature);
        var event = event(eventId);
        var children = BookerFeedbackService.checkedInChildren(booker, event);
        model.addAttribute("event", event);
        model.addAttribute("signature", signature);
        model.addAttribute("children", children);
        model.addAttribute("feedback", bookerFeedbackService.find(booker, event).orElse(null));
        model.addAttribute("saved", Boolean.TRUE.equals(saved));
        model.addAttribute("invalid", Boolean.TRUE.equals(invalid));
        if (children.isEmpty()) {
            // a parent whose children did not come: a page that says so, no form
            response.setStatus(HttpStatus.FORBIDDEN.value());
        }
        return "booker-feedback";
    }

    // not @Transactional: the service is, and an invalid answer goes back to the form instead of failing the commit
    @PostMapping("/bookings/{signature}/feedback/{eventId}")
    public String saveFeedback(
        @PathVariable String signature,
        @PathVariable long eventId,
        @RequestParam(required = false) Integer rating,
        @RequestParam(required = false) String comment
    ) {
        var booker = booker(signature);
        var event = event(eventId);
        var form = "redirect:/bookings/" + signature + "/feedback/" + eventId;
        if (rating == null) {
            return form + "?invalid=true";
        }
        try {
            bookerFeedbackService.save(booker, event, rating, comment);
        } catch (IllegalArgumentException e) {
            return form + "?invalid=true";
        } catch (IllegalStateException e) {
            // their children did not come: the form says so
            return form;
        }
        return form + "?saved=true";
    }

    // what a parent answered, with the children who came and their workshop
    public record FeedbackRow(Booker booker, List<CheckedInChild> children, BookerFeedback feedback) {}

    @GetMapping("/admin/events/{eventId}/feedback")
    @Transactional(readOnly = true)
    public String feedbacks(@PathVariable long eventId, Model model) {
        var event = event(eventId);
        var rows = bookerFeedbackService
            .feedbacks(event)
            .stream()
            .map(feedback ->
                new FeedbackRow(
                    feedback.getBooker(),
                    BookerFeedbackService.checkedInChildren(feedback.getBooker(), event),
                    feedback
                )
            )
            .toList();
        OptionalDouble average = rows
            .stream()
            .mapToInt(row -> row.feedback().getRating())
            .average();
        model.addAttribute("event", event);
        model.addAttribute("rows", rows);
        model.addAttribute("askedCount", BookerFeedbackService.recipients(event).size());
        model.addAttribute("averageRating", average.isPresent() ? "%.1f".formatted(average.getAsDouble()) : null);
        return "event-feedback";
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
