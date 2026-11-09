// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import org.montrealjug.billetterie.entity.DefaultWorkshop;
import org.springframework.data.repository.CrudRepository;

public interface DefaultWorkshopRepository extends CrudRepository<DefaultWorkshop, Long> {
    List<DefaultWorkshop> findAllByOrderByStartTimeAscTitleFrAsc();
}
