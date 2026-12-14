// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.RestAssured;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.security.TestSessions;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

// the Emails page: the emails grouped by moment, each one in a group
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EmailTemplatesListTest {

    @LocalServerPort
    int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    void every_email_is_in_a_group_of_the_page() {
        var page = given()
            .spec(TestSessions.admin())
            .get("/admin/email-templates")
            .then()
            .statusCode(200)
            .extract()
            .asString();

        assertThat(page).contains(
            "data-email-group=\"Parents: registration\"",
            "data-email-group=\"Parents: before the event\"",
            "data-email-group=\"Parents: after the event\"",
            "data-email-group=\"Volunteers\"",
            "data-email-group=\"Expenses\""
        );
        // no email left out of the groups
        assertThat(page).doesNotContain("data-email-group=\"Other\"");
        Arrays.stream(EmailType.values())
            .filter(type -> type != EmailType.BOOKER_DIRECT)
            .forEach(type -> assertThat(page).contains("/admin/email-templates/" + type.name() + "\""));
    }
}
