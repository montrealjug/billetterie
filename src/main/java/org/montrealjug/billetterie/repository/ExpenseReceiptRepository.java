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

    // the number of receipts to review, per volunteer id
    @Query(
        "select r.volunteer.id, count(r) from ExpenseReceipt r " +
            "where r.status = org.montrealjug.billetterie.entity.ExpenseReceipt.Status.PENDING group by r.volunteer.id"
    )
    List<Object[]> countPendingByVolunteer();
}
