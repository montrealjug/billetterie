// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

public interface ExpenseReceiptRepository extends CrudRepository<ExpenseReceipt, Long> {
    @EntityGraph(attributePaths = { "event", "volunteer" })
    List<ExpenseReceipt> findByVolunteerIdOrderByCreationTimeDesc(long volunteerId);

    // per volunteer id and status, the number of receipts still to handle: to review, or approved and not reimbursed
    @Query(
        "select r.volunteer.id, r.status, count(r) from ExpenseReceipt r " +
            "where r.reimbursedTime is null " +
            "and r.status <> org.montrealjug.billetterie.entity.ExpenseReceipt.Status.REJECTED " +
            "group by r.volunteer.id, r.status"
    )
    List<Object[]> countToHandleByVolunteerAndStatus();

    long countByVolunteerIdAndCreationTimeAfter(long volunteerId, java.time.Instant since);

    // all the receipts, with their event: the Data page
    @EntityGraph(attributePaths = { "event" })
    List<ExpenseReceipt> findAllByOrderByPurchaseDateAsc();
}
