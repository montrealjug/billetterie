// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Set;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.server.Cookie;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableConfigurationProperties(SecurityConfiguration.AdminProperties.class)
public class SecurityConfiguration {

    public static final String ADMIN_ROLE = "admin";
    // volunteers sign in to their space only (`/admin/volunteer-space/**`): the event of the day, comments, feedback
    public static final String VOLUNTEER_ROLE = "volunteer";
    public static final String VOLUNTEER_SPACE = "/admin/volunteer-space";
    // the roles of a volunteer (Volunteers page), each with the rights of the ones below (see `VolunteerRole`)
    public static final String WORKSHOP_LEAD_ROLE = "workshop_lead";
    public static final String CHECKIN_ROLE = "checkin";
    public static final String ORGANIZER_ROLE = "organizer";
    // checks a child in or out (check-in volunteers and above): see `CheckInController`
    public static final String VOLUNTEER_SPACE_CHECKIN = VOLUNTEER_SPACE + "/checkin";
    static final String LOGIN_PAGE = "/admin/login";
    static final String LOGOUT_URL = "/admin/logout";
    // the CSRF token of the session, read by the pages' script (see `layouts/csrf_script.jte`)
    static final String CSRF_TOKEN_URL = "/admin/csrf";
    private static final String ACTUATOR_ROLE = "actuator";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    // the scripts of the pages are inline (and Tailwind comes from its CDN, pinned with its integrity hash);
    // the descriptions of the events may show images from any https site
    static final String CONTENT_SECURITY_POLICY = String.join(
        "; ",
        "default-src 'self'",
        "script-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net",
        "style-src 'self' 'unsafe-inline'",
        // `blob:`: the preview of a receipt's photo before sending it
        "img-src 'self' data: blob: https:",
        "font-src 'self' data:",
        "connect-src 'self'",
        "frame-src 'self'",
        // the email preview is the only page shown in a frame, by our own pages
        "frame-ancestors 'self'",
        "form-action 'self'",
        "base-uri 'self'",
        "object-src 'none'"
    );

    // we define the basic auth for actuator before
    // to avoid clash between our security chains, we have to use `securityMatcher`
    // to scope this security chain on the `actuator/**` path only.
    // as `actuator` is `read-only` in the config, we have a small risk of csrf:
    // an attacker could forge a link that, if clicked by a user with saved `actuator`
    // credentials in their browser, could leak some info.
    // as `threaddump` and `heapdump` are also disabled, I think we can live
    // with the threat of leaking our `beans` hierarchy or our `loggers` config
    @Bean
    @Order(0)
    SecurityFilterChain actuatorBasicAuth(HttpSecurity httpSecurity) throws Exception {
        return httpSecurity
            .securityMatchers(securityMatcher -> securityMatcher.requestMatchers("/actuator/**"))
            .authorizeHttpRequests(authorizationRequests -> authorizationRequests.anyRequest().hasRole(ACTUATOR_ROLE))
            .httpBasic(httpBasic -> httpBasic.realmName("actuator realm"))
            .csrf(AbstractHttpConfigurer::disable)
            .cors(AbstractHttpConfigurer::disable)
            .build();
    }

    // CSRF (OWASP CSRF Prevention Cheat Sheet): the changes of the admins and volunteers carry the synchronizer
    // token of their session (a hidden field of the forms, a header of the scripts' requests, both added by
    // `layouts/csrf_script.jte`), on top of the session cookie being `SameSite: Strict` and limited to `/admin`.
    // The public pages are left out: their changes are authorized by the signed personal link, not by a cookie.
    @Bean
    @Order(1)
    SecurityFilterChain appSecurityFilterChain(
        HttpSecurity http,
        AdminProperties adminProperties,
        LoginAttemptService loginAttemptService,
        SessionRegistry sessionRegistry
    ) throws Exception {
        var roleBasedSuccessHandler = new RoleBasedSuccessHandler();
        return http
            .authorizeHttpRequests(authorizeRequests ->
                authorizeRequests
                    // the sign in page, with any parameter (`?error` after a failure): `formLogin().permitAll()`
                    // only permits the exact url; the sign in form needs a CSRF token too
                    .requestMatchers(LOGIN_PAGE, CSRF_TOKEN_URL)
                    .permitAll()
                    // under `/admin` because the session cookie is limited to this path
                    // the volunteer space: what each role adds (see `VolunteerRole`)
                    .requestMatchers(VOLUNTEER_SPACE_CHECKIN)
                    .hasAnyRole(ADMIN_ROLE, CHECKIN_ROLE)
                    .requestMatchers(VOLUNTEER_SPACE + "/notes", VOLUNTEER_SPACE + "/workshops")
                    .hasAnyRole(ADMIN_ROLE, WORKSHOP_LEAD_ROLE)
                    .requestMatchers(VOLUNTEER_SPACE, VOLUNTEER_SPACE + "/**")
                    .hasAnyRole(ADMIN_ROLE, VOLUNTEER_ROLE)
                    // deleting: the admins only (the organizers manage the events without deleting anything)
                    .requestMatchers(HttpMethod.DELETE, "/admin/**")
                    .hasRole(ADMIN_ROLE)
                    .requestMatchers("/admin/defaults/*/delete", "/admin/events/*/meals/*/delete")
                    .hasRole(ADMIN_ROLE)
                    // the events, their default workshops and the notes on the children: the organizers too
                    .requestMatchers(
                        "/admin/events",
                        "/admin/events/**",
                        "/admin/defaults",
                        "/admin/defaults/**",
                        "/admin/participants/**",
                        "/admin/notes/**"
                    )
                    .hasAnyRole(ADMIN_ROLE, ORGANIZER_ROLE)
                    // the page of a family's QR code, to check its children in: the check-in volunteers too
                    .requestMatchers("/admin/bookings/**")
                    .hasAnyRole(ADMIN_ROLE, ORGANIZER_ROLE, CHECKIN_ROLE)
                    .requestMatchers("/admin/**")
                    .hasRole(ADMIN_ROLE)
                    // we can authorize everything else,
                    // as `/actuator/**` is handled first
                    .anyRequest()
                    .permitAll()
            )
            .formLogin(loginForm ->
                loginForm
                    .loginPage(LOGIN_PAGE)
                    // the page asked before signing in (e.g. the feedback link of an email), else the home of the role
                    .successHandler((request, response, authentication) -> {
                        loginAttemptService.succeeded(authentication.getName(), LoginAttemptService.clientOf(request));
                        roleBasedSuccessHandler.onAuthenticationSuccess(request, response, authentication);
                    })
                    // the same message whether the username exists or not
                    .failureHandler((request, response, exception) -> {
                        var username = request.getParameter("username");
                        var client = LoginAttemptService.clientOf(request);
                        loginAttemptService.failed(username, client);
                        var target = loginAttemptService.isLocked(username, client)
                            ? LoginThrottlingFilter.LOCKED_URL
                            : LOGIN_PAGE + "?error";
                        response.sendRedirect(request.getContextPath() + target);
                    })
                    .permitAll()
            )
            .addFilterBefore(new LoginThrottlingFilter(loginAttemptService), UsernamePasswordAuthenticationFilter.class)
            // the page to go back to after signing in: a page, not a script's request nor the logout
            .requestCache(cache -> cache.requestCache(pagesRequestCache()))
            // with CSRF protection, the logout is a POST (a link or an image can't sign someone out)
            .logout(logout ->
                logout
                    .clearAuthentication(true)
                    .invalidateHttpSession(true)
                    .logoutUrl(LOGOUT_URL)
                    .logoutSuccessUrl("/")
                    // the cookie is cleared on its own path (`deleteCookies` would clear it on `/`)
                    .addLogoutHandler(new CookieClearingLogoutHandler(clearedSessionCookie(adminProperties)))
            )
            .exceptionHandling(exceptions ->
                exceptions.accessDeniedHandler((request, response, accessDeniedException) -> {
                    // a volunteer opening an admin page goes back to their space; a refused change is refused
                    if (
                        !(accessDeniedException instanceof CsrfException) &&
                        RoleBasedSuccessHandler.hasRole(request.getUserPrincipal(), VOLUNTEER_ROLE)
                    ) {
                        response.sendRedirect(request.getContextPath() + VOLUNTEER_SPACE);
                    } else {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    }
                })
            )
            // a new session id on sign in (session fixation), and a registry of the sessions to end the ones of
            // a volunteer whose access changed (see `SessionRevocationService`)
            .sessionManagement(session ->
                session
                    .sessionFixation(fixation -> fixation.changeSessionId())
                    .sessionConcurrency(concurrency ->
                        concurrency.maximumSessions(-1).sessionRegistry(sessionRegistry).expiredUrl(LOGIN_PAGE)
                    )
            )
            .csrf(csrf -> csrf.requireCsrfProtectionMatcher(SecurityConfiguration::isAdminChange))
            .headers(headers ->
                headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                    .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                    // the personal links carry a signature: never sent to another site
                    .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                    // the TLS ends at the proxy (`fly.toml`, `force_https`): the requests look insecure to the app
                    .httpStrictTransportSecurity(hsts ->
                        hsts
                            .requestMatcher(AnyRequestMatcher.INSTANCE)
                            .maxAgeInSeconds(Duration.ofDays(365).toSeconds())
                    )
                    .addHeaderWriter(
                        new StaticHeadersWriter(
                            "Permissions-Policy",
                            "camera=(), microphone=(), geolocation=(), payment=()"
                        )
                    )
            )
            // no need for CORS for our `app`, so let's be sure its forbidden
            .cors(AbstractHttpConfigurer::disable)
            .build();
    }

    private static jakarta.servlet.http.Cookie clearedSessionCookie(AdminProperties adminProperties) {
        var cookie = new jakarta.servlet.http.Cookie(adminProperties.sessionCookieName(), null);
        cookie.setPath("/admin");
        cookie.setMaxAge(0);
        cookie.setSecure(true);
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", Cookie.SameSite.STRICT.attributeValue());
        return cookie;
    }

    private static HttpSessionRequestCache pagesRequestCache() {
        var requestCache = new HttpSessionRequestCache();
        requestCache.setRequestMatcher(request -> {
            var accept = request.getHeader("Accept");
            return (
                "GET".equals(request.getMethod()) &&
                accept != null &&
                accept.contains("text/html") &&
                !request.getRequestURI().equals(request.getContextPath() + LOGOUT_URL)
            );
        });
        return requestCache;
    }

    // the changes (not the reads) of the authenticated part of the site
    static boolean isAdminChange(HttpServletRequest request) {
        var path = request.getRequestURI().substring(request.getContextPath().length());
        return !SAFE_METHODS.contains(request.getMethod()) && (path.equals("/admin") || path.startsWith("/admin/"));
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    // tells the registry about the sessions ending (logout, timeout), so it does not keep them
    @Bean
    static HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // admin and actuator accounts from the configuration, volunteers (with a username) from the database
    @Bean
    UserDetailsService userDetailsService(
        PasswordEncoder passwordEncoder,
        AdminProperties adminProperties,
        VolunteerRepository volunteerRepository
    ) {
        var configuredAccounts = configuredAccounts(passwordEncoder, adminProperties);
        return username -> {
            if (configuredAccounts.userExists(username)) {
                return configuredAccounts.loadUserByUsername(username);
            }
            return volunteerRepository
                .findByUsernameIgnoreCase(username)
                .filter(Volunteer::canSignIn)
                .map(volunteer ->
                    User.builder()
                        .username(volunteer.getUsername())
                        .password(volunteer.getPasswordHash())
                        .roles(
                            volunteer
                                .getRole()
                                .securityRoles()
                                .toArray(String[]::new)
                        )
                        .build()
                )
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
        };
    }

    private static InMemoryUserDetailsManager configuredAccounts(
        PasswordEncoder passwordEncoder,
        AdminProperties adminProperties
    ) {
        var adminPassword = passwordEncoder.encode(adminProperties.adminPassword());
        var adminUser = User.builder()
            .username(adminProperties.adminUsername())
            .password(adminPassword)
            .roles(ADMIN_ROLE)
            .build();
        var actuatorPassword = passwordEncoder.encode(adminProperties.actuatorPassword());
        var actuatorUser = User.builder()
            .username(adminProperties.actuatorUsername())
            .password(actuatorPassword)
            .roles(ACTUATOR_ROLE)
            .build();
        return new InMemoryUserDetailsManager(adminUser, actuatorUser);
    }

    // There are properties in server.servlet.session.cookie namespace that can (should?) be used,
    // but setting stuff by code makes it easier to test, as it's not in the `application.yml`
    // currently we don't have a dedicated profile for `test`,
    // so we can't test the values in our `application.yml` used for `prod`
    @Bean
    ServletContextInitializer securityInitializer(AdminProperties adminProperties) {
        return sc -> {
            // disable session identification by URL by forcing Cookie only
            sc.setSessionTrackingModes(Set.of(SessionTrackingMode.COOKIE));
            var sessionCookieConfig = sc.getSessionCookieConfig();
            sessionCookieConfig.setHttpOnly(true);
            sessionCookieConfig.setSecure(true);
            sessionCookieConfig.setName(adminProperties.sessionCookieName());
            // only set Cookie for `/admin` (our authenticated path)
            sessionCookieConfig.setPath("/admin");
            // enforce SameSite: Strict to avoid dealing with csrf
            sessionCookieConfig.setAttribute("SameSite", Cookie.SameSite.STRICT.attributeValue());
        };
    }

    @ConfigurationProperties(prefix = "app.admin")
    record AdminProperties(
        String adminUsername,
        String adminPassword,
        String sessionCookieName,
        String actuatorPassword
    ) {
        String actuatorUsername() {
            return "actuator";
        }
    }
}
