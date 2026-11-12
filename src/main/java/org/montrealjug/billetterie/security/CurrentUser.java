// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The roles of the signed-in user, for the pages: what to show (a button, a link) follows what the security rules let
 * them do (see `SecurityConfiguration`, `VolunteerRole`).
 */
public final class CurrentUser {

    private CurrentUser() {}

    public static boolean has(String role) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return RoleBasedSuccessHandler.hasRole(authentication, role);
    }

    public static boolean isAdmin() {
        return has(SecurityConfiguration.ADMIN_ROLE);
    }

    // the events: the organizers and the admins
    public static boolean canManageEvents() {
        return isAdmin() || has(SecurityConfiguration.ORGANIZER_ROLE);
    }

    // comments and reports on the children, the check-ins and the workshops: the workshop leads and above
    public static boolean isWorkshopLead() {
        return isAdmin() || has(SecurityConfiguration.WORKSHOP_LEAD_ROLE);
    }

    // the check-in of the children: the check-in volunteers and above
    public static boolean canCheckIn() {
        return isAdmin() || has(SecurityConfiguration.CHECKIN_ROLE);
    }
}
