// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The address of the site in the emails' links (personal links, check-in QR codes), from the configuration
 * (`APP_BASE_URL`) rather than from the request: the `Host` header is chosen by whoever sends the request, so
 * someone asking for the personal link of a parent could otherwise point it to their own site (Host header
 * injection) and catch the signature when the parent clicks. Without configuration (local development), the
 * address of the request is used (see `RegistrationController.retrieveBaseUrl`).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BaseUrlFilter extends OncePerRequestFilter {

    static final String ATTRIBUTE = BaseUrlFilter.class.getName() + ".baseUrl";

    private final String baseUrl;

    public BaseUrlFilter(@Value("${app.base-url:}") String baseUrl) {
        this.baseUrl = normalize(baseUrl);
    }

    // an absolute http(s) address without a trailing slash, or null; a wrong value stops the app at startup
    static String normalize(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        var url = baseUrl.strip();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("app.base-url is not a valid address: " + baseUrl, e);
        }
        if (
            !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) ||
            uri.getHost() == null ||
            uri.getQuery() != null ||
            uri.getFragment() != null
        ) {
            throw new IllegalArgumentException("app.base-url must be an http(s) address, like https://example.org");
        }
        return url;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        if (baseUrl != null) {
            request.setAttribute(ATTRIBUTE, baseUrl);
        }
        filterChain.doFilter(request, response);
    }
}
