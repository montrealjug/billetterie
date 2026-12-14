// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import static io.restassured.RestAssured.given;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/**
 * Sessions of the integration tests, signed in as the browsers do: the sign in form and every change carry the
 * CSRF token of the session (see `SecurityConfiguration`). `RestAssured.port` must be set before.
 */
public final class TestSessions {

    public static final String SESSION_COOKIE = "BILLETTERIE_SESSION";
    public static final String CSRF_HEADER = "X-CSRF-TOKEN";

    public record Csrf(String session, String token) {
        // the session cookie and its token, for any request
        public RequestSpecification spec() {
            return new RequestSpecBuilder().addCookie(SESSION_COOKIE, session).addHeader(CSRF_HEADER, token).build();
        }
    }

    private TestSessions() {}

    // the token of a session (a new, anonymous one without `session`), as the pages' script reads it
    public static Csrf csrf(String session) {
        var request = given();
        if (session != null) {
            request.cookie(SESSION_COOKIE, session);
        }
        var response = request.get(SecurityConfiguration.CSRF_TOKEN_URL).then().statusCode(200).extract();
        var newSession = response.cookie(SESSION_COOKIE);
        return new Csrf(newSession != null ? newSession : session, response.jsonPath().getString("token"));
    }

    // posts the sign in form, as the browser does: the response is the redirect after a success or a failure
    public static ExtractableResponse<Response> postLogin(String username, String password) {
        var csrf = csrf(null);
        return given()
            .cookie(SESSION_COOKIE, csrf.session())
            .contentType(ContentType.URLENC)
            .formParam("username", username)
            .formParam("password", password)
            .formParam("_csrf", csrf.token())
            .redirects()
            .follow(false)
            .post(SecurityConfiguration.LOGIN_PAGE)
            .then()
            .extract();
    }

    // a signed in session (cookie and CSRF header) to use with `given().spec(...)`
    public static RequestSpecification signIn(String username, String password) {
        var response = postLogin(username, password);
        if (response.statusCode() != 302 || response.header("Location").contains(SecurityConfiguration.LOGIN_PAGE)) {
            throw new IllegalStateException("Could not sign in as " + username + ": " + response.header("Location"));
        }
        // a new session id and a new token after signing in
        return csrf(response.cookie(SESSION_COOKIE)).spec();
    }

    public static RequestSpecification admin() {
        return signIn("admin", "password");
    }
}
