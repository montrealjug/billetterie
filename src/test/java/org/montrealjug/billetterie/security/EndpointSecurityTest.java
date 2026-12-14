// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.RestAssured;
import io.restassured.specification.RequestSpecification;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.service.VolunteerForm;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Every endpoint of the app, read from Spring MVC, against the access rules (OWASP ASVS V4, access control):
 * the admin pages need an admin, the volunteer space a volunteer (or an admin), every change under `/admin` the
 * CSRF token of the session, and the public endpoints are exactly the reviewed ones below.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EndpointSecurityTest {

    // reviewed: authorized by a signed personal link or an invitation token, or public pages
    static final Set<String> PUBLIC_ENDPOINTS = Set.of(
        "GET /",
        "GET /error",
        "POST /error",
        "PUT /error",
        "DELETE /error",
        "PATCH /error",
        "HEAD /error",
        "OPTIONS /error",
        "POST /check-returning-booker",
        "POST /register-booker",
        "POST /events/{eventId}/registerParticipant",
        "POST /events/{eventId}/registerParticipants",
        "DELETE /events/{eventId}/removeParticipant",
        "GET /bookings/{signature}",
        "GET /bookings/{signature}/delete",
        "POST /bookings/{signature}/delete",
        "GET /bookings/{signature}/feedback/{eventId}",
        // the .ics file of a family (confirmation email), authorized by the signed personal link
        "GET /bookings/{signature}/calendar/{eventId}.ics",
        // the presence confirmation of a family (email « Confirm »), authorized by the signed personal link
        "GET /bookings/{signature}/attendance/{eventId}",
        "POST /bookings/{signature}/attendance/{eventId}",
        "POST /bookings/{signature}/feedback/{eventId}",
        "GET /volunteers/{signature}",
        "POST /volunteers/{signature}/participation",
        "POST /volunteers/{signature}/meal",
        "POST /volunteers/{signature}/diet",
        "POST /volunteers/{signature}/workshop",
        // the link at the bottom of the emails to the parents (and the one-click unsubscribe of the email clients),
        // authorized by the signed personal link
        "GET /unsubscribe/{signature}",
        "POST /unsubscribe/{signature}",
        "POST /unsubscribe/{signature}/resubscribe",
        "GET /volunteer-account/{token}",
        "POST /volunteer-account/{token}",
        "GET /admin/login",
        "GET /admin/csrf"
    );

    @LocalServerPort
    int port;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    @Autowired
    VolunteerService volunteerService;

    @Autowired
    VolunteerRepository volunteerRepository;

    Volunteer volunteer;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        volunteer = volunteerService.save(
            null,
            new VolunteerForm(
                "Endpoint",
                "Checker",
                "endpoint-checker@test.org",
                Volunteer.Diet.NONE,
                null,
                null,
                "endpoint-checker",
                "checking-every-door",
                WorkshopType.ROBOTICS
            )
        );
    }

    @AfterEach
    void tearDown() {
        volunteerRepository.deleteById(volunteer.getId());
    }

    record Endpoint(String method, String pattern) implements Comparable<Endpoint> {
        // a concrete path: any value works, the access rules apply before the controllers
        String path() {
            return pattern.replaceAll("\\{[^}]+}", "1");
        }

        boolean isRead() {
            return method.equals("GET");
        }

        boolean isVolunteerSpace() {
            return pattern.startsWith(SecurityConfiguration.VOLUNTEER_SPACE);
        }

        @Override
        public String toString() {
            return method + " " + pattern;
        }

        @Override
        public int compareTo(Endpoint other) {
            return toString().compareTo(other.toString());
        }
    }

    @Test
    void the_public_endpoints_are_the_reviewed_ones() {
        var publicEndpoints = endpoints()
            .stream()
            .filter(
                endpoint -> !endpoint.pattern().startsWith("/admin/") || PUBLIC_ENDPOINTS.contains(endpoint.toString())
            )
            .map(Endpoint::toString)
            .collect(java.util.stream.Collectors.toCollection(TreeSet::new));

        // a new public endpoint must be reviewed (and added above), a removed one removed
        assertThat(publicEndpoints).containsExactlyInAnyOrderElementsOf(PUBLIC_ENDPOINTS);
    }

    @Test
    void every_admin_endpoint_needs_a_signed_in_user() {
        var anonymous = TestSessions.csrf(null).spec();
        var failures = new ArrayList<String>();
        for (var endpoint : adminEndpoints()) {
            // with the CSRF token of an anonymous session: refused for the missing authentication, not the token
            var response = call(given().spec(anonymous), endpoint);
            var location = response.header("Location");
            if (
                response.statusCode() != 302 || location == null || !location.endsWith(SecurityConfiguration.LOGIN_PAGE)
            ) {
                failures.add(endpoint + " -> " + response.statusCode() + " " + location);
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    void every_admin_change_needs_the_csrf_token() {
        var admin = TestSessions.postLogin("admin", "password").cookie(TestSessions.SESSION_COOKIE);
        var failures = new ArrayList<String>();
        for (var endpoint : adminEndpoints()) {
            if (endpoint.isRead()) {
                continue;
            }
            // the session cookie alone: what a page of another site would send
            var response = call(given().cookie(TestSessions.SESSION_COOKIE, admin), endpoint);
            if (response.statusCode() != 403) {
                failures.add(endpoint + " -> " + response.statusCode());
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    void a_volunteer_only_reaches_the_volunteer_space() {
        var session = TestSessions.signIn("endpoint-checker", "checking-every-door");
        var failures = new ArrayList<String>();
        for (var endpoint : adminEndpoints()) {
            if (endpoint.isVolunteerSpace()) {
                continue;
            }
            var response = call(given().spec(session), endpoint);
            var location = response.header("Location");
            if (
                response.statusCode() != 302 ||
                location == null ||
                !location.endsWith(SecurityConfiguration.VOLUNTEER_SPACE)
            ) {
                failures.add(endpoint + " -> " + response.statusCode() + " " + location);
            }
        }
        assertThat(failures).isEmpty();
    }

    private io.restassured.response.Response call(RequestSpecification request, Endpoint endpoint) {
        return request.redirects().follow(false).accept("text/html").request(endpoint.method(), endpoint.path());
    }

    // the endpoints that need to be signed in: under `/admin`, but the sign in page and its token
    private List<Endpoint> adminEndpoints() {
        return endpoints()
            .stream()
            .filter(
                endpoint -> endpoint.pattern().startsWith("/admin/") && !PUBLIC_ENDPOINTS.contains(endpoint.toString())
            )
            .toList();
    }

    private List<Endpoint> endpoints() {
        var endpoints = new TreeSet<Endpoint>();
        handlerMapping
            .getHandlerMethods()
            .keySet()
            .forEach(info -> {
                var methods = info.getMethodsCondition().getMethods().isEmpty()
                    ? Set.of(RequestMethod.values())
                    : info.getMethodsCondition().getMethods();
                for (var pattern : info.getPatternValues()) {
                    var normalized = pattern.startsWith("/") ? pattern : "/" + pattern;
                    for (var method : methods) {
                        if (method != RequestMethod.TRACE) {
                            endpoints.add(new Endpoint(method.name(), normalized));
                        }
                    }
                }
            });
        assertThat(endpoints).hasSizeGreaterThan(50);
        return List.copyOf(endpoints);
    }
}
