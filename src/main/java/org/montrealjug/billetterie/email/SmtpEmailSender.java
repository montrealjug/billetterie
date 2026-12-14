// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.montrealjug.billetterie.email.EmailConfiguration.EmailProperties;
import org.montrealjug.billetterie.email.EmailModel.EmailToSend;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

class SmtpEmailSender implements EmailSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(SmtpEmailSender.class.getName());

    private final JavaMailSender javaMailSender;
    private final InternetAddress from;
    private final InternetAddress replyTo;

    SmtpEmailSender(JavaMailSender javaMailSender, EmailProperties emailProperties) {
        this.javaMailSender = javaMailSender;
        this.from = emailProperties.from().asInternetAddress();
        this.replyTo = emailProperties.replyTo().asInternetAddress();
    }

    public void send(EmailToSend email) throws MessagingException, IOException {
        var msg = this.javaMailSender.createMimeMessage();
        var helper = new MimeMessageHelper(msg, true, StandardCharsets.UTF_8.name());
        helper.setTo(email.to());
        helper.setFrom(this.from);
        helper.setReplyTo(this.replyTo);
        helper.setSubject(email.subject());
        helper.setText(email.plainText(), email.html());
        // the unsubscribe button of the email clients (one click: a POST on the same link, see `UnsubscribeController`)
        if (email.unsubscribeLink().isPresent()) {
            msg.addHeader("List-Unsubscribe", "<" + email.unsubscribeLink().get() + ">");
            msg.addHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
        }
        if (email.attachment().isPresent()) {
            var attachment = email.attachment().get();
            // the QR code is also shown in the email (`{qrCode}` block)
            if (attachment.isQrCode()) {
                helper.addInline(
                    EmailModel.Attachment.QR_CODE_CONTENT_ID,
                    () -> new ByteArrayInputStream(attachment.content()),
                    attachment.contentType()
                );
            }
            helper.addAttachment(
                attachment.fileName(),
                () -> new ByteArrayInputStream(attachment.content()),
                attachment.contentType()
            );
        }
        LOGGER.info("Sending email with subject {} to {}", email.subject(), email.to());
        this.javaMailSender.send(msg);
    }
}
