// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ParticipantNote;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ParticipantNoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// the comments and alerts written by the volunteers about the children of an event
@Service
public class ParticipantNoteService {

    static final int MAX_TEXT_LENGTH = 2000;

    private final ParticipantNoteRepository noteRepository;

    public ParticipantNoteService(ParticipantNoteRepository noteRepository) {
        this.noteRepository = noteRepository;
    }

    // number of notes and of open alerts, for each child of an event (by participant id)
    public record NoteSummary(long notes, long openAlerts) {}

    /**
     * Adds a note about a child registered (seat or waiting list) to the event.
     *
     * @param author null when written by an admin
     */
    @Transactional
    public ParticipantNote add(
        Event event,
        long participantId,
        Volunteer author,
        String authorName,
        String text,
        boolean alert
    ) {
        var cleanText = text == null ? "" : text.strip();
        if (cleanText.isEmpty()) {
            throw new IllegalArgumentException("The comment is empty");
        }
        if (cleanText.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("The comment is too long (" + MAX_TEXT_LENGTH + " characters max)");
        }
        var participant = event
            .getActivities()
            .stream()
            .flatMap(activity -> activity.getParticipants().stream())
            .map(ActivityParticipant::getParticipant)
            .filter(p -> p.getId() == participantId)
            .findFirst()
            .orElseThrow(() -> new EntityNotFoundException("This child is not registered to the event"));
        var note = new ParticipantNote();
        note.setEvent(event);
        note.setParticipant(participant);
        note.setAuthor(author);
        note.setAuthorName(authorName);
        note.setText(cleanText);
        note.setAlert(alert);
        return noteRepository.save(note);
    }

    // the summaries of several events at once (one query): event id -> participant id -> summary
    public Map<Long, Map<Long, NoteSummary>> summariesByEventAndParticipant(List<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        return noteRepository
            .findByEventIn(events)
            .stream()
            .collect(
                Collectors.groupingBy(
                    note -> note.getEvent().getId(),
                    Collectors.groupingBy(
                        note -> note.getParticipant().getId(),
                        Collectors.teeing(
                            Collectors.counting(),
                            Collectors.filtering(ParticipantNote::isOpenAlert, Collectors.counting()),
                            NoteSummary::new
                        )
                    )
                )
            );
    }

    // open alerts of each booker (by email), all events: one ⚠️ per alert
    public Map<String, Long> openAlertsByBooker() {
        return noteRepository
            .findByAlertTrueAndResolvedTimeIsNull()
            .stream()
            .collect(
                Collectors.groupingBy(note -> note.getParticipant().getBooker().getEmail(), Collectors.counting())
            );
    }

    public List<ParticipantNote> notesOfParticipant(long participantId) {
        return noteRepository.findByParticipantIdOrderByCreationTimeDesc(participantId);
    }

    public List<ParticipantNote> notesOfBooker(String bookerEmail) {
        return noteRepository.findByParticipantBookerEmailOrderByCreationTimeDesc(bookerEmail);
    }

    // an admin handled the alert: no more ⚠️
    @Transactional
    public ParticipantNote resolve(long noteId) {
        var note = noteRepository.findById(noteId).orElseThrow(() -> new EntityNotFoundException("Note not found"));
        if (note.getResolvedTime() == null) {
            note.setResolvedTime(Instant.now());
        }
        return note;
    }
}
