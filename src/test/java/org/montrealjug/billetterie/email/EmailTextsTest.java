// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.TemplateEngine;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.support.ResourceBundleMessageSource;

// the texts editable by the admins: subject, intro and outro around the generated content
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
    void toHtml_should_escape_and_keep_line_breaks() {
        assertThat(EmailTexts.toHtml("<b>a</b>\r\nb")).isEqualTo("&lt;b&gt;a&lt;/b&gt;<br>b");
    }

    @Test
    void write_should_use_custom_subject_intro_and_outro_with_variables() {
        var custom = new EmailTexts("Bonjour {firstName}", "Intro pour {firstName} {lastName}", "Outro <signature>");
        var writer = new EmailWriter(templateEngine, type -> custom);
        var email = EmailWriterTest.forReturningBooker();
        var variables = email.variables();

        var written = writer.write(email);

        var firstName = variables.get("firstName");
        assertThat(written.subject()).isEqualTo("Bonjour " + firstName);
        assertThat(written.plainText().strip())
            .startsWith("Intro pour " + firstName + " " + variables.get("lastName"))
            .contains("Outro <signature>");
        assertThat(written.html())
            .contains("Intro pour " + firstName)
            // the admin's text is escaped in html
            .contains("Outro &lt;signature&gt;");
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
            "Bonjour {firstName}, rendez-vous le {eventDate} : {link}",
            "https://billetterie.test"
        );

        var written = writer.write(email);

        assertThat(written.subject()).isEqualTo("Aide pour Atelier de mai");
        assertThat(written.plainText())
            .contains("Bonjour Julie, rendez-vous le 16/05/2026 : https://billetterie.test/volunteers/signature")
            // default signature from messages.properties
            .contains("L'équipe Devoxx4Kids Québec");
        assertThat(written.html()).contains("https://billetterie.test/volunteers/signature");
        assertThat(written.to().getAddress()).isEqualTo("julie@example.com");
    }
}
