// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.util.Set;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.WorkshopType;

/**
 * What an admin types to create or update a volunteer.
 *
 * @param email    optional: without it, no message and no personal link
 * @param username optional: without it, the volunteer can't sign in
 * @param password blank: keep the current one (never stored in clear, see {@link VolunteerService})
 */
public record VolunteerForm(
    String firstName,
    String lastName,
    String email,
    Volunteer.Diet diet,
    Set<Volunteer.Allergy> allergies,
    String dietNotes,
    String username,
    String password,
    WorkshopType defaultWorkshopType
) {
    // only the identity: used by the CSV import and the tests
    public static VolunteerForm of(String firstName, String lastName, String email) {
        return new VolunteerForm(firstName, lastName, email, Volunteer.Diet.NONE, Set.of(), null, null, null, null);
    }

    // the toString of a record would print the password
    @Override
    public String toString() {
        return "VolunteerForm[firstName=%s, lastName=%s, email=%s, username=%s]".formatted(
            firstName,
            lastName,
            email,
            username
        );
    }
}
