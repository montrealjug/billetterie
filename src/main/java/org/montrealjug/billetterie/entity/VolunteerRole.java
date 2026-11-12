// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import java.util.List;

/**
 * What a volunteer can do (Volunteers page). Each role has the rights of the ones below it, but Check-in and
 * Workshop lead are two separate roles of the same level:
 * <ul>
 *   <li>{@link #VOLUNTEER}: their space (the event of the day, the parents' feedback, their expenses and feedback);</li>
 *   <li>{@link #WORKSHOP_LEAD}: also comments and reports on the children, sees the check-ins and the workshops;</li>
 *   <li>{@link #CHECKIN}: also checks the children in and out (event of the day, page of a QR code);</li>
 *   <li>{@link #ORGANIZER}: also everything about the events (board, creation, emails, meals, defaults), without
 *   deleting anything; not the bookers, the volunteers, the emails nor the data;</li>
 *   <li>{@link #ADMIN}: everything.</li>
 * </ul>
 */
public enum VolunteerRole {
    VOLUNTEER("Volontaire / Volunteer", List.of("volunteer")),
    WORKSHOP_LEAD("Responsable d'atelier / Workshop lead", List.of("volunteer", "workshop_lead")),
    CHECKIN("Check-in", List.of("volunteer", "checkin")),
    ORGANIZER("Organisateur / Organizer", List.of("volunteer", "workshop_lead", "checkin", "organizer")),
    ADMIN("Admin", List.of("volunteer", "workshop_lead", "checkin", "organizer", "admin"));

    private final String label;
    // the Spring Security roles of a volunteer with this role (see `SecurityConfiguration`)
    private final List<String> securityRoles;

    VolunteerRole(String label, List<String> securityRoles) {
        this.label = label;
        this.securityRoles = securityRoles;
    }

    public String label() {
        return label;
    }

    public List<String> securityRoles() {
        return securityRoles;
    }
}
