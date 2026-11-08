// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.time.Duration;
import java.util.Collection;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;

public class EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);

    private final EmailSender emailSender;
    private final EmailWriter emailWriter;
    // the pause between two emails of a throttled sending (see `sendEmails`)
    private final Duration throttlePause;

    EmailService(EmailSender emailSender, EmailWriter emailWriter) {
        this(emailSender, emailWriter, 50);
    }

    EmailService(EmailSender emailSender, EmailWriter emailWriter, int throttlePerMinute) {
        this.emailSender = emailSender;
        this.emailWriter = emailWriter;
        this.throttlePause = Duration.ofMillis(60_000L / Math.max(1, throttlePerMinute));
    }

    @Async
    public void sendEmail(Email email) {
        send(email, null);
    }

    // with the texts edited in a sending popup
    @Async
    public void sendEmail(Email email, EmailTexts texts) {
        send(email, texts);
    }

    @Async
    public void sendEmails(Collection<? extends Email> emails) {
        sendEmails(emails, null, false);
    }

    /**
     * Sends emails in the background.
     * @param texts the texts edited in the sending popup (null: the texts of the email type)
     * @param throttled spaces the emails out ({@link #throttlePerMinute()} per minute), so a big sending stays
     *                  under the limits of the email provider
     */
    @Async
    public void sendEmails(Collection<? extends Email> emails, EmailTexts texts, boolean throttled) {
        var first = true;
        for (Email email : emails) {
            if (throttled && !first) {
                try {
                    Thread.sleep(throttlePause);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOGGER.warn("throttled sending interrupted: some emails were not sent");
                    return;
                }
            }
            first = false;
            // in this (background) thread: through the public methods, which the tests can follow
            if (texts == null) {
                sendEmail(email);
            } else {
                sendEmail(email, texts);
            }
        }
    }

    public int throttlePerMinute() {
        return (int) (60_000L / throttlePause.toMillis());
    }

    private void send(Email email, EmailTexts texts) {
        try {
            var emailToSend = texts == null ? this.emailWriter.write(email) : this.emailWriter.write(email, texts);
            this.emailSender.send(emailToSend);
        } catch (Exception e) {
            LOGGER.error("error while sending email", e);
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
