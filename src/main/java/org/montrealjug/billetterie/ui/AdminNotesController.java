// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.util.List;
import org.montrealjug.billetterie.service.ParticipantNoteService;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

// the admins read the volunteers' notes on a child (⚠️ in the events and bookers pages) and handle the alerts
@RestController
@RequestMapping(value = "/admin", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminNotesController {

    private final ParticipantNoteService participantNoteService;

    public AdminNotesController(ParticipantNoteService participantNoteService) {
        this.participantNoteService = participantNoteService;
    }

    @GetMapping("/participants/{participantId}/notes")
    @Transactional(readOnly = true)
    public List<NoteView> notesOfParticipant(@PathVariable long participantId) {
        return participantNoteService.notesOfParticipant(participantId).stream().map(NoteView::of).toList();
    }

    // the alert was handled: no more ⚠️
    @PostMapping("/notes/{noteId}/resolve")
    @Transactional
    public NoteView resolve(@PathVariable long noteId) {
        return NoteView.of(participantNoteService.resolve(noteId));
    }
}
