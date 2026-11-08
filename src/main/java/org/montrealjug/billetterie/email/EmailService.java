// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.util.Collection;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;

public class EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);

    private final EmailSender emailSender;
    private final EmailWriter emailWriter;

    EmailService(EmailSender emailSender, EmailWriter emailWriter) {
        this.emailSender = emailSender;
        this.emailWriter = emailWriter;
    }

    @Async
    public void sendEmail(Email email) {
        try {
            var emailToSend = this.emailWriter.write(email);
            this.emailSender.send(emailToSend);
        } catch (Exception e) {
            LOGGER.error("error while sending email", e);
        }
    }

    @Async
    public void sendEmails(Collection<? extends Email> emails) {
        for (Email context : emails) {
            this.sendEmail(context);
        }
    }

    /**
     * Sends an email now, in the caller's thread: for the emails that must not be lost silently (a receipt the site
     * does not keep), so the caller can tell the user and let them try again.
     * @throws IllegalStateException if the email could not be sent
     */
    public void sendNow(Email email) {
        try {
            this.emailSender.send(this.emailWriter.write(email));
        } catch (Exception e) {
            LOGGER.error("error while sending email", e);
            throw new IllegalStateException("The email could not be sent", e);
        }
    }

    // renders an email without sending it, with the given (possibly unsaved) texts: used by the admin preview
    public EmailPreview preview(Email email, EmailTexts texts) {
        var written = this.emailWriter.write(email, texts);
        return new EmailPreview(written.subject(), written.html(), written.plainText());
    }

    public record EmailPreview(String subject, String html, String plainText) {}
}
