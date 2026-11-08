// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import jakarta.mail.internet.InternetAddress;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.Temporal;
import java.util.*;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.ui.PresentationActivityParticipant;

public class EmailModel {

    // to use in email templates via Email implementation utility methods
    private static final DateTimeFormatter FR_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy").withLocale(
        Locale.CANADA_FRENCH
    );
    private static final DateTimeFormatter EN_DATE_FORMAT = DateTimeFormatter.ofPattern("MM/dd/yyyy").withLocale(
        Locale.CANADA_FRENCH
    );
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("H:mm a").withLocale(
        Locale.CANADA_FRENCH
    );
    private static final DateTimeFormatter ISO_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern(
        "yyyy-MM-dd'T'HH:mm:ss"
    ).withLocale(Locale.CANADA_FRENCH);
    private static final DateTimeFormatter ISO_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withLocale(
        Locale.CANADA_FRENCH
    );

    // the events take place in Montréal
    private static final ZoneId EVENT_ZONE = Event.ZONE;

    private EmailModel() {
        // model class
    }

    public enum EmailType {
        AFTER_BOOKING,
        AFTER_REGISTRATION,
        AFTER_PARTICIPANTS_CHANGES,
        PARTICIPANT_UPGRADED,
        RETURNING_BOOKER,
        LAST_REMINDER,
        NO_PARTICIPANT_REMINDER,
        // messages to volunteers, written by an admin (the texts are only defaults for the admin)
        VOLUNTEER_ALL("volunteer_message"),
        VOLUNTEER_CHECKED_IN("volunteer_message"),
        // asks the volunteers of an event for their feedback (link to the feedback form of the volunteer space)
        VOLUNTEER_FEEDBACK("volunteer_message"),
        // invites a volunteer to create their account (link to choose their password)
        VOLUNTEER_INVITATION("volunteer_message"),
        // tells a volunteer why their expense receipt was refused (link to their expenses)
        VOLUNTEER_RECEIPT_REJECTED("volunteer_message"),
        // a PDF receipt sent by a volunteer, emailed to the team (the PDF is not kept by the site)
        EXPENSE_RECEIPT_PDF("expense_receipt"),
        // messages to the parents of an event, written by an admin
        BOOKER_PARTICIPANTS("booker_message"),
        BOOKER_WAITING_LIST("booker_message"),
        // a free message to one parent: no editable default texts
        BOOKER_DIRECT("booker_message");

        // several types can share the same templates
        private final String templateName;

        EmailType() {
            this.templateName = this.name().toLowerCase();
        }

        EmailType(String templateName) {
            this.templateName = templateName;
        }

        public String subjectKey() {
            return this.name().toLowerCase();
        }

        public String plainTextTemplate() {
            return "email/%s-plain.jte".formatted(templateName);
        }

        public String htmlTextTemplate() {
            return "email/%s-html.jte".formatted(templateName);
        }

        public boolean isVolunteerMessage() {
            return (
                this == VOLUNTEER_ALL ||
                this == VOLUNTEER_CHECKED_IN ||
                this == VOLUNTEER_FEEDBACK ||
                this == VOLUNTEER_INVITATION ||
                this == VOLUNTEER_RECEIPT_REJECTED
            );
        }

        public boolean isBookerMessage() {
            return this == BOOKER_PARTICIPANTS || this == BOOKER_WAITING_LIST || this == BOOKER_DIRECT;
        }

        // the subject and body are written when sending: the texts are only the defaults of the popup
        public boolean isAdminMessage() {
            return isVolunteerMessage() || isBookerMessage();
        }

        // the `{variable}` placeholders available in the editable texts of this type
        public List<String> variables() {
            return switch (this) {
                case AFTER_REGISTRATION, RETURNING_BOOKER -> List.of("firstName", "lastName");
                case VOLUNTEER_INVITATION -> List.of("firstName", "lastName", "username", "link");
                case EXPENSE_RECEIPT_PDF -> List.of(
                    "firstName",
                    "lastName",
                    "volunteerEmail",
                    "amount",
                    "description",
                    "receiptDate",
                    "event",
                    "link"
                );
                case VOLUNTEER_RECEIPT_REJECTED -> List.of(
                    "firstName",
                    "lastName",
                    "amount",
                    "description",
                    "receiptDate",
                    "reason",
                    "link"
                );
                case
                    VOLUNTEER_ALL,
                    VOLUNTEER_CHECKED_IN,
                    VOLUNTEER_FEEDBACK,
                    BOOKER_PARTICIPANTS,
                    BOOKER_WAITING_LIST,
                    BOOKER_DIRECT -> List.of("firstName", "lastName", "event", "eventDate", "link");
                default -> List.of("firstName", "lastName", "event", "eventDate");
            };
        }
    }

    public interface Email {
        EmailType type();
        InternetAddress to();

        default Optional<byte[]> qrCode() {
            return Optional.empty();
        }

        // the file attached to the email: the QR code of the check-in, unless the email has another one
        default Optional<Attachment> attachment() {
            return qrCode().map(Attachment::qrCode);
        }

        // values of the `{variable}` placeholders of the editable texts
        default Map<String, String> variables() {
            return Map.of();
        }

        // a subject chosen when sending (e.g. a message to volunteers), instead of the type's subject
        default Optional<String> subjectOverride() {
            return Optional.empty();
        }

        // only the event's variables: lets a sending popup show the real values, the personal ones are kept
        static Map<String, String> eventVariables(Event event) {
            if (event == null) {
                return Map.of();
            }
            var variables = new HashMap<>(variablesOf("", "", event));
            variables.remove("firstName");
            variables.remove("lastName");
            return variables;
        }

        static Map<String, String> variablesOf(String firstName, String lastName, Event event) {
            var variables = new HashMap<String, String>();
            variables.put("firstName", Objects.requireNonNullElse(firstName, ""));
            variables.put("lastName", Objects.requireNonNullElse(lastName, ""));
            if (event != null) {
                variables.put("event", Objects.requireNonNullElse(event.getTitle(), ""));
                variables.put("eventDate", event.getDate() != null ? FR_DATE_FORMAT.format(event.getDate()) : "");
            }
            return variables;
        }

        default String formatDateFr(Temporal temporal) {
            return FR_DATE_FORMAT.format(temporal);
        }

        default String formatDateEn(Temporal temporal) {
            return EN_DATE_FORMAT.format(temporal);
        }

        default String formatTime(Temporal temporal) {
            return TIME_FORMAT.format(temporal);
        }

        default String formatForDateTimeAttribute(Temporal temporal) {
            if (temporal.isSupported(ChronoField.HOUR_OF_DAY)) {
                return ISO_DATE_TIME_FORMAT.format(temporal);
            } else if (temporal.isSupported(ChronoField.DAY_OF_MONTH)) {
                return ISO_DATE_FORMAT.format(temporal);
            } else {
                throw new UnsupportedOperationException("Unsupported temporal type: " + temporal.getClass());
            }
        }

        static Email afterBooking(Booker booker, Event event, Set<ActivityParticipant> participants) {
            return new AfterBookingEmail(booker, event, participants);
        }

        static Email afterRegistration(Booker booker, String baseUrl) {
            return new AfterRegistrationEmail(booker, baseUrl);
        }

        static Email afterParticipantsChanges(
            Booker booker,
            List<PresentationActivityParticipant> participants,
            Event event,
            String baseUrl,
            byte[] qrCode
        ) {
            return new AfterParticipantsChangesEmail(booker, participants, event, baseUrl, Optional.of(qrCode));
        }

        static Email participantUpgraded(
            Booker booker,
            PresentationActivityParticipant participantActivity,
            Event event,
            String baseUrl,
            byte[] qrCode
        ) {
            return new ParticipantUpgraded(booker, participantActivity, event, baseUrl, Optional.of(qrCode));
        }

        static Email returningBooker(Booker booker, String baseUrl) {
            return new ReturningBookingEmail(booker, baseUrl);
        }

        static Email lastReminder(
            Booker booker,
            List<PresentationActivityParticipant> participants,
            Event event,
            String baseUrl,
            byte[] qrCode
        ) {
            return new LastReminderEmail(booker, participants, event, baseUrl, Optional.of(qrCode));
        }

        static Email noParticipantReminder(Booker booker, Event event, String baseUrl) {
            return new NoParticipantReminderEmail(booker, event, baseUrl);
        }

        static Email volunteerMessage(
            EmailType type,
            Volunteer volunteer,
            Event event,
            String subject,
            String body,
            String baseUrl
        ) {
            return volunteerMessage(type, volunteer, event, subject, body, baseUrl, null, Map.of());
        }

        // with the path of the link (from the base url) and values of more `{variables}`
        static Email volunteerMessage(
            EmailType type,
            Volunteer volunteer,
            Event event,
            String subject,
            String body,
            String baseUrl,
            String linkPath,
            Map<String, String> moreVariables
        ) {
            if (!type.isVolunteerMessage()) {
                throw new IllegalArgumentException("Not a volunteer message type: " + type);
            }
            return new VolunteerMessageEmail(type, volunteer, event, subject, body, baseUrl, linkPath, moreVariables);
        }

        // `to`: the team's address, from the configuration
        static Email expenseReceipt(String to, ExpenseReceiptEmail.Receipt receipt, byte[] pdf, String baseUrl) {
            try {
                return new ExpenseReceiptEmail(new InternetAddress(to, true), receipt, pdf, baseUrl);
            } catch (jakarta.mail.internet.AddressException e) {
                throw new IllegalArgumentException("Invalid address of the receipts: " + to, e);
            }
        }

        static Email bookerMessage(
            EmailType type,
            Booker booker,
            Event event,
            String subject,
            String body,
            String baseUrl
        ) {
            if (!type.isBookerMessage()) {
                throw new IllegalArgumentException("Not a booker message type: " + type);
            }
            return new BookerMessageEmail(type, booker, event, subject, body, baseUrl);
        }

        private static InternetAddress fromBooker(Booker booker) {
            try {
                return new InternetAddress(
                    booker.getEmail(),
                    "%s %s".formatted(booker.getFirstName(), booker.getLastName()),
                    StandardCharsets.UTF_8.name()
                );
            } catch (UnsupportedEncodingException e) {
                throw new IllegalArgumentException(e);
            }
        }
    }

    // must be public to be used in jte template
    public record AfterBookingEmail(
        Booker booker,
        Event event,
        Set<ActivityParticipant> participants
    ) implements Email {
        public AfterBookingEmail(Booker booker, Event event, Set<ActivityParticipant> participants) {
            this.booker = booker;
            this.event = event;
            this.participants = participants instanceof SortedSet ? participants : new TreeSet<>(participants);
        }

        @Override
        public EmailType type() {
            return EmailType.AFTER_BOOKING;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
        }

        public String registrationLink() {
            return "https://placeholder_for_registration_link.test";
        }
    }

    public record AfterRegistrationEmail(Booker booker, String baseUrl) implements Email {
        @Override
        public EmailType type() {
            return EmailType.AFTER_REGISTRATION;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), null);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }
    }

    public record AfterParticipantsChangesEmail(
        Booker booker,
        List<PresentationActivityParticipant> participants,
        Event event,
        String baseUrl,
        Optional<byte[]> qrCode
    ) implements Email {
        @Override
        public EmailType type() {
            return EmailType.AFTER_PARTICIPANTS_CHANGES;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }
    }

    public record ParticipantUpgraded(
        Booker booker,
        PresentationActivityParticipant participant,
        Event event,
        String baseUrl,
        Optional<byte[]> qrCode
    ) implements Email {
        @Override
        public EmailType type() {
            return EmailType.PARTICIPANT_UPGRADED;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }
    }

    public record ReturningBookingEmail(Booker booker, String baseUrl) implements Email {
        @Override
        public EmailType type() {
            return EmailType.RETURNING_BOOKER;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), null);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }
    }

    public record LastReminderEmail(
        Booker booker,
        List<PresentationActivityParticipant> participants,
        Event event,
        String baseUrl,
        Optional<byte[]> qrCode
    ) implements Email {
        @Override
        public EmailType type() {
            return EmailType.LAST_REMINDER;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }
    }

    // sent to bookers who registered their email but no participant to the active event
    public record NoParticipantReminderEmail(Booker booker, Event event, String baseUrl) implements Email {
        @Override
        public EmailType type() {
            return EmailType.NO_PARTICIPANT_REMINDER;
        }

        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        @Override
        public Map<String, String> variables() {
            return Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
        }

        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }

        // lets the booker remove their email from our system (wrong address, changed their mind, etc.)
        public String deletionLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature() + "/delete";
        }

        // when the booker registered their email, in Montréal time
        public ZonedDateTime bookerRegistrationTime() {
            return booker.getCreationTime().atZone(EVENT_ZONE);
        }
    }

    // a message written by an admin to a volunteer: subject and body come from the sending form
    public record VolunteerMessageEmail(
        EmailType type,
        Volunteer volunteer,
        Event event,
        String subject,
        String body,
        String baseUrl,
        // the link of the email, from the base url (null: the volunteer's personal page)
        String linkPath,
        Map<String, String> moreVariables
    ) implements Email {
        public VolunteerMessageEmail {
            moreVariables = moreVariables == null ? Map.of() : Map.copyOf(moreVariables);
        }

        @Override
        public InternetAddress to() {
            try {
                return new InternetAddress(
                    volunteer.getEmail(),
                    "%s %s".formatted(volunteer.getFirstName(), volunteer.getLastName()),
                    StandardCharsets.UTF_8.name()
                );
            } catch (UnsupportedEncodingException e) {
                throw new IllegalArgumentException(e);
            }
        }

        // the feedback form of the event (after signing in), else the volunteer's personal page (participation, meal)
        public String personalLink() {
            if (linkPath != null) {
                return baseUrl + linkPath;
            }
            if (type == EmailType.VOLUNTEER_FEEDBACK && event != null) {
                return baseUrl + "/admin/volunteer-space/feedback/" + event.getId();
            }
            return baseUrl + "/volunteers/" + volunteer.getEmailSignature();
        }

        public String linkLabel() {
            return switch (type) {
                case VOLUNTEER_FEEDBACK -> "Donner mon feedback / Give my feedback";
                case VOLUNTEER_INVITATION -> "Créer mon mot de passe / Create my password";
                case VOLUNTEER_RECEIPT_REJECTED -> "Mes notes de frais / My expenses";
                default -> "Votre page bénévole / Your volunteer page";
            };
        }

        @Override
        public Map<String, String> variables() {
            var variables = Email.variablesOf(volunteer.getFirstName(), volunteer.getLastName(), event);
            variables.putAll(moreVariables);
            variables.put("link", personalLink());
            return variables;
        }

        @Override
        public Optional<String> subjectOverride() {
            return Optional.of(EmailTexts.substitute(subject, variables()));
        }

        public String bodyText() {
            return EmailTexts.substitute(body, variables()).strip();
        }

        public String bodyHtml() {
            return EmailTexts.toHtml(bodyText());
        }
    }

    // a message written by an admin to a parent (booker) of an event: subject and body come from the sending form
    public record BookerMessageEmail(
        EmailType type,
        Booker booker,
        Event event,
        String subject,
        String body,
        String baseUrl
    ) implements Email {
        @Override
        public InternetAddress to() {
            return Email.fromBooker(booker);
        }

        // the booker's page to manage their children's registrations
        public String registrationLink() {
            return baseUrl + "/bookings/" + booker.getEmailSignature();
        }

        // a direct message is only what the admin wrote
        public boolean withRegistrationLink() {
            return type != EmailType.BOOKER_DIRECT;
        }

        @Override
        public Map<String, String> variables() {
            var variables = Email.variablesOf(booker.getFirstName(), booker.getLastName(), event);
            variables.put("link", registrationLink());
            return variables;
        }

        @Override
        public Optional<String> subjectOverride() {
            return Optional.of(EmailTexts.substitute(subject, variables()));
        }

        public String bodyText() {
            return EmailTexts.substitute(body, variables()).strip();
        }

        public String bodyHtml() {
            return EmailTexts.toHtml(bodyText());
        }
    }

    // a file attached to an email
    public record Attachment(String fileName, String contentType, byte[] content) {
        static Attachment qrCode(byte[] content) {
            return new Attachment("qrCode.jpg", "image/jpeg", content);
        }

        @Override
        public String toString() {
            // the logs (no-op sender) show the file, never its bytes
            return "Attachment[" + fileName + ", " + contentType + ", " + content.length + " bytes]";
        }
    }

    /**
     * A PDF receipt sent by a volunteer from their space, emailed to the team with the PDF attached: the site keeps
     * the expense (amount, date, status) but never the PDF. The values are copied when sending (no lazy entity).
     */
    public record ExpenseReceiptEmail(
        InternetAddress to,
        Receipt receipt,
        byte[] pdf,
        String baseUrl
    ) implements Email {
        public record Receipt(
            long id,
            String firstName,
            String lastName,
            String volunteerEmail,
            String amount,
            String description,
            String receiptDate,
            String event
        ) {}

        @Override
        public EmailType type() {
            return EmailType.EXPENSE_RECEIPT_PDF;
        }

        // where the admins approve or reject it
        public String reviewLink() {
            return baseUrl + "/admin/volunteers?pendingReceiptsOnly=true";
        }

        @Override
        public Map<String, String> variables() {
            var variables = new HashMap<String, String>();
            variables.put("firstName", receipt.firstName());
            variables.put("lastName", receipt.lastName());
            variables.put("volunteerEmail", Objects.requireNonNullElse(receipt.volunteerEmail(), ""));
            variables.put("amount", receipt.amount());
            variables.put("description", receipt.description());
            variables.put("receiptDate", receipt.receiptDate());
            variables.put("event", Objects.requireNonNullElse(receipt.event(), ""));
            variables.put("link", reviewLink());
            return variables;
        }

        @Override
        public Optional<Attachment> attachment() {
            return Optional.of(new Attachment("recu-" + receipt.id() + ".pdf", "application/pdf", pdf));
        }
    }

    record EmailToSend(
        InternetAddress to,
        String subject,
        String plainText,
        String html,
        Optional<Attachment> attachment
    ) {}
}
