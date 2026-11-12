// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

// after signing in: the page asked before (saved request), else the home page of the role
public class RoleBasedSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    static final String ADMIN_HOME = "/admin/events";

    @Override
    protected String determineTargetUrl(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) {
        // the admins and the organizers: the events board
        if (
            hasRole(authentication, SecurityConfiguration.ADMIN_ROLE) ||
            hasRole(authentication, SecurityConfiguration.ORGANIZER_ROLE)
        ) {
            return ADMIN_HOME;
        }
        if (hasRole(authentication, SecurityConfiguration.VOLUNTEER_ROLE)) {
            return SecurityConfiguration.VOLUNTEER_SPACE;
        }
        // e.g. the actuator account: nothing to show in the app
        return "/";
    }

    public static boolean hasRole(Principal principal, String role) {
        return (
            principal instanceof Authentication authentication &&
            authentication
                .getAuthorities()
                .stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()))
        );
    }
}
