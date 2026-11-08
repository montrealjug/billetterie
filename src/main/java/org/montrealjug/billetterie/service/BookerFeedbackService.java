// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.hibernate.Hibernate;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.BookerFeedback;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.repository.BookerFeedbackRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The feedback of the parents on an event: only the parents of a child who came (checked in) are asked, and only
 * they can answer, with their personal link.
 */
@Service
public class BookerFeedbackService {

    // a child who came to a workshop of the event
    public record CheckedInChild(String firstName, String workshop) {}

    private final BookerFeedbackRepository bookerFeedbackRepository;

    public BookerFeedbackService(BookerFeedbackRepository bookerFeedbackRepository) {
        this.bookerFeedbackRepository = bookerFeedbackRepository;
    }

    // the parents of the children checked in at the event, once each, except the blacklisted ones
    public static List<Booker> recipients(Event event) {
        Map<String, Booker> bookers = new LinkedHashMap<>();
        checkedIn(event)
            .map(participation -> participation.getParticipant().getBooker())
            .filter(booker -> !booker.isBlacklisted())
            .forEach(booker -> bookers.putIfAbsent(booker.getEmail(), booker));
        // the emails are written asynchronously, after the transaction: load the (lazy) bookers now
        bookers.values().forEach(Hibernate::initialize);
        return List.copyOf(bookers.values());
    }

    // the children of the parent who came to the event, with their workshop
    public static List<CheckedInChild> checkedInChildren(Booker booker, Event event) {
        return checkedIn(event)
            .filter(participation -> participation.getParticipant().getBooker().getEmail().equals(booker.getEmail()))
            .map(participation ->
                new CheckedInChild(
                    participation.getParticipant().getFirstName(),
                    participation.getActivity().getTitle()
                )
            )
            .toList();
    }

    public static boolean canGiveFeedback(Booker booker, Event event) {
        return !checkedInChildren(booker, event).isEmpty();
    }

    @Transactional(readOnly = true)
    public Optional<BookerFeedback> find(Booker booker, Event event) {
        return bookerFeedbackRepository.findByBookerEmailAndEventId(booker.getEmail(), event.getId());
    }

    // a new answer replaces the previous one of the parent
    @Transactional
    public BookerFeedback save(Booker booker, Event event, int rating, String comment) {
        if (!canGiveFeedback(booker, event)) {
            throw new IllegalStateException("Only the parents of a child who came give a feedback");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("The rating is from 1 to 5");
        }
        var text = comment == null || comment.isBlank() ? null : comment.strip();
        if (text != null && text.length() > BookerFeedback.MAX_COMMENT) {
            throw new IllegalArgumentException("The comment is too long");
        }
        var feedback = find(booker, event).orElseGet(() -> new BookerFeedback(booker, event));
        feedback.update(rating, text, Instant.now());
        return bookerFeedbackRepository.save(feedback);
    }

    @Transactional(readOnly = true)
    public List<BookerFeedback> feedbacks(Event event) {
        return bookerFeedbackRepository.findByEventIdOrderByUpdateTimeDesc(event.getId());
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> countsByEvent() {
        Map<Long, Long> counts = new LinkedHashMap<>();
        bookerFeedbackRepository.countByEvent().forEach(row -> counts.put((Long) row[0], (Long) row[1]));
        return counts;
    }

    // the checked-in seats of the event, morning workshops first
    private static Stream<ActivityParticipant> checkedIn(Event event) {
        return event
            .getActivities()
            .stream()
            .sorted(Comparator.comparing(Activity::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
            .flatMap(activity -> activity.getNonWaitingParticipants().stream())
            .filter(participation -> participation.getCheckInTime() != null);
    }
}
