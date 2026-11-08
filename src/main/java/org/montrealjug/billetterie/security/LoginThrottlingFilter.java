// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses the sign in of a locked username (see {@link LoginAttemptService}) before its password is checked:
 * a locked account can't be guessed, even with the right password.
 */
class LoginThrottlingFilter extends OncePerRequestFilter {

    static final String LOCKED_URL = SecurityConfiguration.LOGIN_PAGE + "?locked";

    private final LoginAttemptService loginAttemptService;

    LoginThrottlingFilter(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(
            "POST".equals(request.getMethod()) && SecurityConfiguration.LOGIN_PAGE.equals(request.getServletPath())
        );
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        if (loginAttemptService.isLocked(request.getParameter("username"), LoginAttemptService.clientOf(request))) {
            response.sendRedirect(request.getContextPath() + LOCKED_URL);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
