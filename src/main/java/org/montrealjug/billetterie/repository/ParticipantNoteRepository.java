// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ParticipantNote;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.CrudRepository;

public interface ParticipantNoteRepository extends CrudRepository<ParticipantNote, Long> {
    // the notes are always read with what they are about (no lazy loading per note)
    @EntityGraph(attributePaths = { "participant", "event" })
    List<ParticipantNote> findByEventIn(List<Event> events);

    @EntityGraph(attributePaths = { "participant", "participant.booker", "event" })
    List<ParticipantNote> findByParticipantIdOrderByCreationTimeDesc(long participantId);

    @EntityGraph(attributePaths = { "participant", "participant.booker", "event" })
    List<ParticipantNote> findByParticipantBookerEmailOrderByCreationTimeDesc(String bookerEmail);

    @EntityGraph(attributePaths = { "participant", "participant.booker" })
    List<ParticipantNote> findByAlertTrueAndResolvedTimeIsNull();
}
