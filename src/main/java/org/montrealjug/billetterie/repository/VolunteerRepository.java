// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import java.util.Optional;
import org.montrealjug.billetterie.entity.Volunteer;
import org.springframework.data.repository.CrudRepository;

public interface VolunteerRepository extends CrudRepository<Volunteer, Long> {
    List<Volunteer> findAllByOrderByLastNameAscFirstNameAsc();

    Optional<Volunteer> findByEmailIgnoreCase(String email);

    Optional<Volunteer> findByEmailSignature(String emailSignature);

    Optional<Volunteer> findByUsernameIgnoreCase(String username);

    Optional<Volunteer> findByAccountTokenHash(String accountTokenHash);
}
