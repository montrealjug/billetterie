// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.TemplateEngine;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.support.ResourceBundleMessageSource;

// the whole email is editable by the admins: subject, heading and body, with variables, lists and buttons
@SpringBootTest
class EmailTextsTest {

    @Autowired
    TemplateEngine templateEngine;

    @Autowired
    ResourceBundleMessageSource messageSource;

    @Test
    void substitute_should_replace_known_variables_and_keep_unknown_ones() {
        var text = EmailTexts.substitute("Hi {firstName}, see {unknown}", Map.of("firstName", "Julie"));

        assertThat(text).isEqualTo("Hi Julie, see {unknown}");
    }

    @Test
    void the_body_has_paragraphs_lists_buttons_and_separators() {
        var body = EmailBody.render(
            "Bonjour {firstName},\nligne 2\n\n{children}\n[Voir <mes> enfants]({link})\n---\nHi",
            Map.of("firstName", "Julie", "link", "https://billetterie.test/bookings/abc"),
            Map.of("children", EmailBody.Block.list(List.of("Léa (7 ans)", "Tom <script>")))
        );

        assertThat(body.html())
            .contains("<tr><td>Bonjour Julie,<br>ligne 2</td></tr>")
            .contains("<li>L&eacute;a (7 ans)</li><li>Tom &lt;script&gt;</li>")
            .contains("href=\"https://billetterie.test/bookings/abc\"")
            .contains(">Voir &lt;mes&gt; enfants</a>")
            .contains("<hr");
        assertThat(body.plain())
            .contains("Bonjour Julie,\nligne 2")
            .contains("- Léa (7 ans)\n- Tom <script>")
            .contains("Voir <mes> enfants : https://billetterie.test/bookings/abc")
            .contains("---\nHi");
    }

    @Test
    void the_body_has_bold_words_and_alerts() {
        var body = EmailBody.render(
            "Venez **{firstName}** !\n\n!! IMPORTANT : confirmez **vite** {firstName}",
            Map.of("firstName", "<Léa>"),
            Map.of()
        );

        assertThat(body.html())
            .contains("Venez <strong>&lt;L&eacute;a&gt;</strong> !")
            // the alert: its title orange and bigger, the rest bold, still escaped
            .contains("color: #f0690a; font-size: 1.25em; font-weight: bold;\">⚠ IMPORTANT :</span>")
            .contains("<strong>confirmez vite &lt;L&eacute;a&gt;</strong>")
            .doesNotContain("<Léa>", "!!");
        assertThat(body.plain()).contains("Venez <Léa> !", "⚠ IMPORTANT : confirmez vite <Léa>").doesNotContain("**");
    }

    @Test
    void the_text_of_the_admins_and_users_is_never_read_as_html() {
        var body = EmailBody.render(
            "<b>{firstName}</b>\n[Click](javascript:alert(1))",
            Map.of("firstName", "<img src=x onerror=alert(1)>"),
            Map.of()
        );

        assertThat(body.html())
            .contains("&lt;b&gt;&lt;img src=x onerror=alert(1)&gt;&lt;/b&gt;")
            // a button only links to a web page: anything else stays text
            .doesNotContain("href=\"javascript")
            .contains("[Click](javascript:alert(1))");
    }

    @Test
    void write_should_use_the_custom_subject_heading_and_body_with_variables() {
        var custom = new EmailTexts(
            "Bonjour {firstName}",
            "Titre de {firstName}",
            "Texte pour {firstName} {lastName}\n\n[Inscrire mes enfants]({link})"
        );
        var writer = new EmailWriter(templateEngine, type -> custom);
        var email = EmailWriterTest.forReturningBooker();
        var variables = email.variables();

        var written = writer.write(email);

        var firstName = variables.get("firstName");
        assertThat(written.subject()).isEqualTo("Bonjour " + firstName);
        assertThat(written.plainText().strip())
            .startsWith("Texte pour " + firstName + " " + variables.get("lastName"))
            .contains("Inscrire mes enfants : " + variables.get("link"));
        assertThat(written.html())
            .contains("<h1>Titre de " + firstName + "</h1>")
            .contains("Inscrire mes enfants</a>");
    }

    @Test
    void every_email_type_has_default_texts_with_a_body() {
        for (var type : EmailType.values()) {
            var defaults = EmailTemplateService.defaults(messageSource, type);
            assertThat(defaults.subject())
                .as(type + " subject")
                .isNotBlank();
            assertThat(defaults.heading())
                .as(type + " heading")
                .isNotBlank();
            assertThat(defaults.body())
                .as(type + " body")
                .isNotBlank();
        }
    }

    @Test
    void every_line_of_the_default_texts_is_a_key_and_its_value() throws java.io.IOException {
        // a real line break inside a text (instead of `\n`) cuts it and leaves a line without key
        var lines = new String(
            getClass().getResourceAsStream("/messages.properties").readAllBytes(),
            java.nio.charset.StandardCharsets.UTF_8
        ).lines();

        assertThat(lines.filter(line -> !line.isBlank() && !line.startsWith("#"))).allMatch(line -> line.contains("="));
    }

    @Test
    void the_parents_feedback_email_has_a_button_to_the_form() {
        var defaults = EmailTemplateService.defaults(messageSource, EmailType.BOOKER_FEEDBACK);

        assertThat(defaults.body()).contains("[Donner mon avis / Give my feedback]({link})").contains("Hi {firstName}");
    }

    @Test
    void the_presence_is_announced_in_the_confirmation_and_asked_with_a_button() {
        var confirmation = EmailTemplateService.defaults(messageSource, EmailType.AFTER_PARTICIPANTS_CHANGES);
        assertThat(confirmation.subject()).startsWith("Inscription confirmée").contains("Registration confirmed");
        assertThat(confirmation.body())
            .contains("3 jours avant l'événement", "3 days before the event", "Voici les inscriptions de vos enfants")
            .contains("{calendar}");

        var attendance = EmailTemplateService.defaults(messageSource, EmailType.BOOKER_ATTENDANCE);
        assertThat(attendance.body()).contains(
            "[Je confirme leur présence]({link})",
            "[I confirm their presence]({link})"
        );
    }

    @Test
    void the_registration_email_says_it_is_to_register_the_children() {
        var defaults = EmailTemplateService.defaults(messageSource, EmailType.AFTER_REGISTRATION);

        // not only "confirm your email": the button is the way to register the children
        assertThat(defaults.subject()).contains("inscrivez vos enfants", "register your children");
        assertThat(defaults.body())
            .contains("[Inscrire mes enfants]({link})", "[Register my children]({link})")
            .contains("ne sont pas encore inscrits", "are not registered yet");
    }

    @Test
    void write_should_send_the_volunteer_message_with_its_own_subject_and_body() {
        var writer = new EmailWriter(templateEngine, messageSource);
        var volunteer = new Volunteer();
        volunteer.setFirstName("Julie");
        volunteer.setLastName("Bénévole");
        volunteer.setEmail("julie@example.com");
        volunteer.setEmailSignature("signature");
        var event = new Event();
        event.setTitle("Atelier de mai");
        event.setDate(LocalDate.of(2026, 5, 16));
        var email = Email.volunteerMessage(
            EmailType.VOLUNTEER_ALL,
            volunteer,
            event,
            "Aide pour {event}",
            "Bonjour {firstName}, rendez-vous le {eventDate}\n[Ma page]({link})",
            "https://billetterie.test"
        );

        var written = writer.write(email);

        assertThat(written.subject()).isEqualTo("Aide pour Atelier de mai");
        assertThat(written.plainText())
            .contains("Bonjour Julie, rendez-vous le 16/05/2026")
            .contains("Ma page : https://billetterie.test/volunteers/signature");
        assertThat(written.html()).contains("https://billetterie.test/volunteers/signature");
        assertThat(written.to().getAddress()).isEqualTo("julie@example.com");
    }
}
