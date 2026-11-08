// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import java.util.Optional;
import org.montrealjug.billetterie.entity.Booker;
import org.springframework.data.repository.CrudRepository;

// the blacklisted bookers can't register children anymore
public interface BookerRepository extends CrudRepository<Booker, String> {
    Optional<Booker> findByEmailSignature(String emailSignature);

    List<Booker> findByBlacklistedTrue();
}
