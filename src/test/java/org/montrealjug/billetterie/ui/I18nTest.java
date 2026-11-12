// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.RestAssured;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

// the public pages in one language at a time: French by default, English on demand (kept in a cookie)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class I18nTest {

    @LocalServerPort
    int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    void every_text_of_the_site_exists_in_french_and_in_english() throws IOException {
        var french = load("/ui.properties");
        var english = load("/ui_en.properties");

        assertThat(french).isNotEmpty();
        assertThat(english.keySet()).containsExactlyInAnyOrderElementsOf(french.keySet());
        french.forEach((key, value) ->
            assertThat((String) value)
                .as(key.toString())
                .isNotBlank()
        );
        english.forEach((key, value) ->
            assertThat((String) value)
                .as(key.toString())
                .isNotBlank()
        );
    }

    @Test
    void the_pages_are_in_french_by_default_and_in_english_on_demand() {
        // no language asked: French
        var french = given().get("/admin/login").then().statusCode(200).extract();
        assertThat(french.asString()).contains("<html lang=\"fr\"", ">Connexion<").doesNotContain("Sign in");

        // the browser in English: English
        assertThat(given().header("Accept-Language", "en-CA,en;q=0.9").get("/admin/login").then().extract().asString())
            .contains("<html lang=\"en\"", ">Sign in<")
            .doesNotContain("Connexion");

        // the switch: English, kept in the `lang` cookie for the next pages
        var english = given().get("/admin/login?lang=en").then().statusCode(200).extract();
        assertThat(english.asString()).contains(">Sign in<");
        var cookie = english.cookie("lang");
        assertThat(cookie).isEqualTo("en");
        assertThat(given().cookie("lang", cookie).get("/admin/login").then().extract().asString()).contains(
            ">Sign in<"
        );
    }

    private static Properties load(String path) throws IOException {
        var properties = new Properties();
        try (var input = I18nTest.class.getResourceAsStream(path)) {
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
