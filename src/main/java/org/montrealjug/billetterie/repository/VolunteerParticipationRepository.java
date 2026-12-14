// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.repository;

import java.util.List;
import java.util.Optional;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerParticipation;
import org.springframework.data.repository.CrudRepository;

public interface VolunteerParticipationRepository extends CrudRepository<VolunteerParticipation, Long> {
    Optional<VolunteerParticipation> findByVolunteerAndEvent(Volunteer volunteer, Event event);

    List<VolunteerParticipation> findByEvent(Event event);

    List<VolunteerParticipation> findByVolunteer(Volunteer volunteer);

    List<VolunteerParticipation> findByEventIn(List<Event> events);

    List<VolunteerParticipation> findAll();
}
