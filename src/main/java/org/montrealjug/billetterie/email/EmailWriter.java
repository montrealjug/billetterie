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

class EmailWriter {

    private final TemplateEngine templateEngine;
    // editable texts (subject, intro, outro) of each email type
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
        var emailType = email.type();
        var resolvedTexts = texts.withVariables(email.variables());
        var subject = email.subjectOverride().orElse(resolvedTexts.subject());
        var plainText = this.writeTemplate(emailType.plainTextTemplate(), email, resolvedTexts);
        var htmlText = this.writeTemplate(emailType.htmlTextTemplate(), email, resolvedTexts);
        return new EmailToSend(email.to(), subject, plainText, htmlText, email.attachment());
    }

    private String writeTemplate(String templateName, Email email, EmailTexts texts) {
        var templateOutput = new StringOutput();
        templateEngine.render(templateName, Map.of("context", email, "texts", texts), templateOutput);
        return templateOutput.toString();
    }
}
