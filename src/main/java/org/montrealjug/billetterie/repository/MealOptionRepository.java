// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.MealOption;
import org.springframework.data.repository.CrudRepository;

public interface MealOptionRepository extends CrudRepository<MealOption, Long> {
    List<MealOption> findByEventOrderByPositionAscIdAsc(Event event);
}
