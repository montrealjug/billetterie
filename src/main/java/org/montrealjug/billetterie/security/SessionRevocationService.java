// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

/**
 * Ends the sessions of an account whose access changed (OWASP ASVS V3.3.3): a volunteer deleted, renamed, or
 * given a new password is signed out at their next request, instead of keeping their session until it expires.
 */
@Service
public class SessionRevocationService {

    private final SessionRegistry sessionRegistry;

    public SessionRevocationService(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    public void revokeSessions(String username) {
        if (username == null) {
            return;
        }
        sessionRegistry
            .getAllPrincipals()
            .stream()
            .filter(principal -> principal instanceof UserDetails user && user.getUsername().equalsIgnoreCase(username))
            .flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
            .forEach(SessionInformation::expireNow);
    }
}
