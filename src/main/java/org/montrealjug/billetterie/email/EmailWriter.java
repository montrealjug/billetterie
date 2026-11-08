// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.Map;
import java.util.function.Function;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailToSend;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.springframework.context.support.ResourceBundleMessageSource;

/**
 * Writes an email from its editable texts (see {@link EmailTexts}): the subject, the heading and the body with their
 * `{variables}` and `{blocks}`, in the same HTML layout for every email, and as plain text.
 */
class EmailWriter {

    static final String HTML_TEMPLATE = "email/message-html.jte";
    static final String PLAIN_TEMPLATE = "email/message-plain.jte";

    private final TemplateEngine templateEngine;
    // the editable texts of each email type
    private final Function<EmailType, EmailTexts> textsProvider;

    // default texts only (from `messages.properties`)
    EmailWriter(TemplateEngine templateEngine, ResourceBundleMessageSource messageSource) {
        this(templateEngine, type -> EmailTemplateService.defaults(messageSource, type));
    }

    EmailWriter(TemplateEngine templateEngine, Function<EmailType, EmailTexts> textsProvider) {
        this.templateEngine = templateEngine;
        this.textsProvider = textsProvider;
    }

    EmailToSend write(Email email) {
        return write(email, textsProvider.apply(email.type()));
    }

    // `texts` lets an admin preview unsaved texts
    EmailToSend write(Email email, EmailTexts texts) {
        var variables = email.variables();
        var subject = email.subjectOverride().orElse(EmailTexts.substitute(texts.subject(), variables));
        var heading = EmailTexts.substitute(texts.heading(), variables);
        var body = EmailBody.render(email.bodyOverride().orElse(texts.body()), variables, email.blocks());
        var params = Map.<String, Object>of(
            "subject",
            subject,
            "heading",
            heading == null || heading.isBlank() ? subject : heading,
            "body",
            body
        );
        return new EmailToSend(
            email.to(),
            subject,
            writeTemplate(PLAIN_TEMPLATE, params),
            writeTemplate(HTML_TEMPLATE, params),
            email.attachment()
        );
    }

    private String writeTemplate(String templateName, Map<String, Object> params) {
        var templateOutput = new StringOutput();
        templateEngine.render(templateName, params, templateOutput);
        return templateOutput.toString();
    }
}
