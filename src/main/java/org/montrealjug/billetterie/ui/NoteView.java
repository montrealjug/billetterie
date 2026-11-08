// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.montrealjug.billetterie.entity.ParticipantNote;

// what the admin popups show of a volunteer's note (never the entity itself)
public record NoteView(
    long id,
    String child,
    String booker,
    String event,
    String author,
    String text,
    boolean alert,
    boolean open,
    String date
) {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(
        ZoneId.of("America/Toronto")
    );

    public static NoteView of(ParticipantNote note) {
        var participant = note.getParticipant();
        var booker = participant.getBooker();
        return new NoteView(
            note.getId(),
            participant.getFirstName() + " " + participant.getLastName(),
            booker.getFirstName() + " " + booker.getLastName(),
            note.getEvent().getTitle(),
            note.getAuthorName(),
            note.getText(),
            note.isAlert(),
            note.isOpenAlert(),
            DATE.format(note.getCreationTime())
        );
    }
}
