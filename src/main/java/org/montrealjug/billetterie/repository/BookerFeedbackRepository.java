// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.montrealjug.billetterie.entity.BookerFeedback;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookerFeedbackRepository extends JpaRepository<BookerFeedback, Long> {
    Optional<BookerFeedback> findByBookerEmailAndEventId(String bookerEmail, long eventId);

    @EntityGraph(attributePaths = "booker")
    List<BookerFeedback> findByEventIdOrderByUpdateTimeDesc(long eventId);

    @EntityGraph(attributePaths = "booker")
    List<BookerFeedback> findByEventIdInOrderByUpdateTimeDesc(Collection<Long> eventIds);
}
