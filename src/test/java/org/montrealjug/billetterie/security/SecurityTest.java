// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import io.restassured.RestAssured;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.montrealjug.billetterie.security.SecurityConfiguration.AdminProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = RANDOM_PORT)
public class SecurityTest {

    @LocalServerPort
    private int port;

    @BeforeEach
    public void setUp() {
        RestAssured.port = port;
    }

    @Autowired
    AdminProperties adminProperties;

    @ParameterizedTest
    @ValueSource(strings = { "events", "bookers" })
    void anonymous_user_should_be_redirected_to_login_to_access_admin_pages(String adminPage) {
        // `/admin/$page` -> `/admin/login` if not authenticated
        given()
            .redirects()
            .follow(false)
            .get("/admin/%s".formatted(adminPage))
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
    }

    @Test
    void admin_credentials_should_be_set_by_admin_properties_with_expected_redirects() {
        // login success -> `/admin/events`
        var success = TestSessions.postLogin(adminProperties.adminUsername(), adminProperties.adminPassword());
        assertThat(success.statusCode()).isEqualTo(302);
        assertThat(success.header("Location")).isEqualTo("http://localhost:" + port + "/admin/events");
        // login failed -> back to the sign in page, with a message
        var failure = TestSessions.postLogin(adminProperties.adminUsername(), "not-expected-password");
        assertThat(failure.statusCode()).isEqualTo(302);
        assertThat(failure.header("Location")).isEqualTo("http://localhost:" + port + "/admin/login?error");
        // which shows the error (the page is public, whatever its parameters)
        given()
            .get("/admin/login?error")
            .then()
            .statusCode(200)
            .body(org.hamcrest.Matchers.containsString("Identifiant ou mot de passe incorrect"));
    }

    @Test
    void the_sign_in_form_needs_the_csrf_token_of_the_session() {
        var csrf = TestSessions.csrf(null);

        // a sign in posted from another site (login CSRF) has no token
        given()
            .cookie(TestSessions.SESSION_COOKIE, csrf.session())
            .formParam("username", adminProperties.adminUsername())
            .formParam("password", adminProperties.adminPassword())
            .redirects()
            .follow(false)
            .post("/admin/login")
            .then()
            .statusCode(403);
    }

    @Test
    void a_username_is_locked_after_too_many_failures_even_with_the_right_password() {
        // the volunteers and the admin share the sign in form: a username that does not exist is locked too
        var username = "brute-forced-" + System.nanoTime();
        for (int i = 1; i < LoginAttemptService.MAX_FAILURES_PER_CLIENT; i++) {
            assertThat(TestSessions.postLogin(username, "guess-" + i).header("Location")).endsWith(
                "/admin/login?error"
            );
        }
        assertThat(TestSessions.postLogin(username, "last-guess").header("Location")).endsWith("/admin/login?locked");
        assertThat(TestSessions.postLogin(username, "any").header("Location")).endsWith("/admin/login?locked");
        given()
            .get("/admin/login?locked")
            .then()
            .statusCode(200)
            .body(org.hamcrest.Matchers.containsString("réessayez dans 15 minutes"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "/admin/bookers", "/admin/logout" })
    void signing_in_should_go_back_to_the_page_asked_but_never_to_the_logout(String asked) {
        var anonymous = TestSessions.csrf(null);
        given()
            .cookie(TestSessions.SESSION_COOKIE, anonymous.session())
            .accept("text/html")
            .redirects()
            .follow(false)
            .get(asked)
            .then()
            .statusCode(302);

        var location = given()
            .cookie(TestSessions.SESSION_COOKIE, anonymous.session())
            .formParam("username", adminProperties.adminUsername())
            .formParam("password", adminProperties.adminPassword())
            .formParam("_csrf", anonymous.token())
            .redirects()
            .follow(false)
            .post("/admin/login")
            .then()
            .statusCode(302)
            .extract()
            .header("Location");

        assertThat(location).startsWith(
            "http://localhost:" + port + (asked.equals("/admin/logout") ? "/admin/events" : asked)
        );
    }

    @Test
    void admin_session_cookie_should_be_secured_and_with_given_name() {
        var response = TestSessions.postLogin(adminProperties.adminUsername(), adminProperties.adminPassword());
        var cookie = response.detailedCookie(adminProperties.sessionCookieName());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(cookie.isSecured()).isTrue();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/admin");
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }

    @Test
    void signing_in_should_give_a_new_session_id() {
        var anonymous = TestSessions.csrf(null);
        var response = given()
            .cookie(TestSessions.SESSION_COOKIE, anonymous.session())
            .formParam("username", adminProperties.adminUsername())
            .formParam("password", adminProperties.adminPassword())
            .formParam("_csrf", anonymous.token())
            .redirects()
            .follow(false)
            .post("/admin/login")
            .then()
            .statusCode(302)
            .extract();

        // session fixation: the id known before signing in is worthless
        assertThat(response.cookie(TestSessions.SESSION_COOKIE)).isNotBlank().isNotEqualTo(anonymous.session());
    }

    @ParameterizedTest
    @ValueSource(strings = { "bookers", "events" })
    void admin_should_access_admin_page(String adminPage) {
        given()
            .spec(TestSessions.admin())
            .get("http://localhost:" + port + "/admin/%s".formatted(adminPage))
            .then()
            .statusCode(200);
    }

    @Test
    void the_pages_should_send_the_security_headers() {
        for (var page : new String[] { "/", "/admin/login" }) {
            given()
                .get(page)
                .then()
                .statusCode(200)
                .header("Content-Security-Policy", SecurityConfiguration.CONTENT_SECURITY_POLICY)
                .header("X-Frame-Options", "SAMEORIGIN")
                .header("X-Content-Type-Options", "nosniff")
                .header("Referrer-Policy", "same-origin")
                .header("Strict-Transport-Security", org.hamcrest.Matchers.startsWith("max-age=31536000"))
                .header("Permissions-Policy", org.hamcrest.Matchers.containsString("camera=()"));
        }
    }

    @Test
    void logout_should_logout_and_redirect_to_index() {
        var session = TestSessions.admin();
        // a link (GET) can't sign out
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/logout")
            .then()
            .statusCode(org.hamcrest.Matchers.not(302));
        given().spec(session).get("/admin/events").then().statusCode(200);
        // logout, posted with the token
        var logout = given()
            .spec(session)
            .redirects()
            .follow(false)
            .post("/admin/logout")
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/")
            .extract()
            .detailedCookie(adminProperties.sessionCookieName());
        assertThat(logout.getPath()).isEqualTo("/admin");
        assertThat(logout.getValue()).isEmpty();
        assertThat(logout.getExpiryDate()).isBefore(new Date());
        // `/admin/events` -> `/admin/login`: the session is gone
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/events")
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
    }

    @ParameterizedTest
    @ValueSource(strings = { "books", "events" })
    void admin_should_not_accept_basic_auth(String adminPage) {
        // 401 for basic auth and admin credentials
        given()
            .redirects()
            .follow(false)
            .auth()
            .basic(adminProperties.adminUsername(), adminProperties.adminPassword())
            .get("http://localhost:" + port + "/admin/%s".formatted(adminPage))
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
        // 401 for basic auth and actuator credentials
        given()
            .redirects()
            .follow(false)
            .auth()
            .basic(adminProperties.actuatorUsername(), adminProperties.actuatorPassword())
            .get("http://localhost:" + port + "/admin/%s".formatted(adminPage))
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
    }

    @Test
    void actuator_should_be_secured_with_basic_auth_and_actuator_credentials() {
        // 401 on unauthenticated direct access
        given()
            .get("http://localhost:" + port + "/actuator")
            .then()
            .statusCode(401)
            .header("WWW-Authenticate", "Basic realm=\"actuator realm\", charset=\"UTF-8\"");
        // 200 with basic auth
        given()
            .auth()
            .basic(adminProperties.actuatorUsername(), adminProperties.actuatorPassword())
            .get("http://localhost:" + port + "/actuator")
            .then()
            .statusCode(200);
        // 403 with admin credentials
        given()
            .spec(TestSessions.admin())
            .get("http://localhost:" + port + "/actuator")
            .then()
            .statusCode(403);
    }
}
