// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import java.util.Optional;
import org.montrealjug.billetterie.entity.BookerFeedback;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BookerFeedbackRepository extends JpaRepository<BookerFeedback, Long> {
    Optional<BookerFeedback> findByBookerEmailAndEventId(String bookerEmail, long eventId);

    @EntityGraph(attributePaths = "booker")
    List<BookerFeedback> findByEventIdOrderByUpdateTimeDesc(long eventId);

    // event id, number of feedbacks
    @Query("select f.event.id, count(f) from BookerFeedback f group by f.event.id")
    List<Object[]> countByEvent();
}
