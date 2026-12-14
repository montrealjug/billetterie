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
import org.montrealjug.billetterie.entity.ExpenseReceipt;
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
        VOLUNTEER_ALL,
        VOLUNTEER_CHECKED_IN,
        // asks the volunteers of an event for their feedback (link to the feedback form of the volunteer space)
        VOLUNTEER_FEEDBACK,
        // invites a volunteer to create their account (link to choose their password)
        VOLUNTEER_INVITATION,
        // tells a volunteer why their expense receipt was refused (link to their expenses)
        VOLUNTEER_RECEIPT_REJECTED,
        // the receipt (photo or PDF) of a volunteer's expense, emailed to the team (the site never keeps it)
        EXPENSE_RECEIPT,
        // messages to the parents of an event, written by an admin
        BOOKER_PARTICIPANTS,
        BOOKER_WAITING_LIST,
        // asks the parents of the children who came (checked in) for their feedback (link to the feedback form)
        BOOKER_FEEDBACK,
        // asks the parents of the children with a seat to confirm that they come (link to the confirmation page)
        BOOKER_ATTENDANCE,
        // to every parent (but the blacklisted ones): the active event is open, register your children
        BOOKER_PROMOTION,
        // a free message to one parent: no editable default texts
        BOOKER_DIRECT;

        public String subjectKey() {
            return this.name().toLowerCase();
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
            return (
                this == BOOKER_PARTICIPANTS ||
                this == BOOKER_WAITING_LIST ||
                this == BOOKER_FEEDBACK ||
                this == BOOKER_ATTENDANCE ||
                this == BOOKER_PROMOTION ||
                this == BOOKER_DIRECT
            );
        }

        // the subject and body are written when sending: the texts are only the defaults of the popup
        public boolean isAdminMessage() {
            return isVolunteerMessage() || isBookerMessage();
        }

        // the `{variable}` placeholders available in the editable texts of this type
        public List<String> variables() {
            return switch (this) {
                case AFTER_REGISTRATION, RETURNING_BOOKER -> List.of("firstName", "lastName", "link");
                case AFTER_BOOKING, AFTER_PARTICIPANTS_CHANGES, LAST_REMINDER -> List.of(
                    "firstName",
                    "lastName",
                    "event",
                    "eventDate",
                    "eventDateEn",
                    "location",
                    "link"
                );
                case PARTICIPANT_UPGRADED -> List.of(
                    "firstName",
                    "lastName",
                    "event",
                    "eventDate",
                    "eventDateEn",
                    "location",
                    "participant",
                    "participantEn",
                    "link"
                );
                case NO_PARTICIPANT_REMINDER -> List.of(
                    "firstName",
                    "lastName",
                    "event",
                    "eventDate",
                    "eventDateEn",
                    "location",
                    "registrationDate",
                    "registrationDateEn",
                    "registrationTime",
                    "link",
                    "deletionLink"
                );
                case VOLUNTEER_INVITATION -> List.of("firstName", "lastName", "username", "link");
                case EXPENSE_RECEIPT -> List.of(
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
                    BOOKER_FEEDBACK,
                    BOOKER_ATTENDANCE,
                    BOOKER_PROMOTION,
                    BOOKER_DIRECT -> List.of(
                    "firstName",
                    "lastName",
                    "event",
                    "eventDate",
                    "eventDateEn",
                    "location",
                    "link"
                );
            };
        }

        // the `{block}` placeholders (alone on their line) available in the editable texts of this type
        public List<String> blocks() {
            return switch (this) {
                case AFTER_BOOKING -> List.of("activities", "activitiesEn");
                case AFTER_PARTICIPANTS_CHANGES -> List.of("participants", "participantsEn", "calendar", "qrCode");
                case LAST_REMINDER -> List.of("participants", "participantsEn", "qrCode");
                case PARTICIPANT_UPGRADED -> List.of("calendar", "qrCode");
                default -> List.of();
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

        // values of the `{block}` placeholders (lists computed from the data)
        default Map<String, EmailBody.Block> blocks() {
            return Map.of();
        }

        // a body written when sending (e.g. a message to volunteers), instead of the type's body
        default Optional<String> bodyOverride() {
            return Optional.empty();
        }

        // a subject chosen when sending (e.g. a message to volunteers), instead of the type's subject
        default Optional<String> subjectOverride() {
            return Optional.empty();
        }

        // the link at the bottom of the email (and in its `List-Unsubscribe` header) to stop receiving the
        // announcements: in the emails to the parents
        default Optional<String> unsubscribeLink() {
            return Optional.empty();
        }

        static Optional<String> unsubscribeLinkOf(Booker booker, String baseUrl) {
            if (baseUrl == null || booker.getEmailSignature() == null) {
                return Optional.empty();
            }
            return Optional.of(baseUrl + "/unsubscribe/" + booker.getEmailSignature());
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
                variables.put("event", Objects.requireNonNullElse(event.getBilingualTitle(), ""));
                variables.put("eventDate", event.getDate() != null ? FR_DATE_FORMAT.format(event.getDate()) : "");
                variables.put("eventDateEn", event.getDate() != null ? EN_DATE_FORMAT.format(event.getDate()) : "");
                variables.put("location", Objects.requireNonNullElse(event.getLocation(), ""));
            }
            return variables;
        }

        // the variables of a booker's email, with the link to their bookings
        static Map<String, String> bookerVariables(Booker booker, Event event, String registrationLink) {
            var variables = variablesOf(booker.getFirstName(), booker.getLastName(), event);
            variables.put("link", registrationLink);
            return variables;
        }

        // the children of a booker, one line each: in French, or in English
        static Map<String, EmailBody.Block> participantBlocks(List<PresentationActivityParticipant> participants) {
            return Map.of(
                "participants",
                EmailBody.Block.list(
                    participants
                        .stream()
                        .map(p -> childLine(p, false))
                        .toList()
                ),
                "participantsEn",
                EmailBody.Block.list(
                    participants
                        .stream()
                        .map(p -> childLine(p, true))
                        .toList()
                )
            );
        }

        // the buttons to add the event to a calendar: Google, Outlook, and the .ics file (Apple and the others)
        static Optional<EmailBody.Block> calendarBlock(
            Event event,
            List<PresentationActivityParticipant> participants,
            Booker booker,
            String baseUrl
        ) {
            var links = CalendarLinks.of(event, participants, booker, baseUrl);
            if (links == null) {
                return Optional.empty();
            }
            return Optional.of(
                EmailBody.Block.buttons(
                    List.of(
                        Map.entry("📅 Google Calendar", links.google()),
                        Map.entry("📅 Outlook", links.outlook()),
                        Map.entry("📅 Apple / .ics", links.ics())
                    )
                )
            );
        }

        static String childLine(PresentationActivityParticipant registration, boolean english) {
            var child = registration.participant();
            var line = "%s %s (%d %s)".formatted(
                child.getFirstName(),
                child.getLastName(),
                child.getAge(),
                english ? "years old" : "ans"
            );
            if (registration.isWaiting()) {
                line += english ? " - ON WAITING LIST" : " - SUR LISTE D'ATTENTE";
            }
            return line;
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
        static Email expenseReceipt(
            String to,
            ExpenseReceiptEmail.Receipt receipt,
            ExpenseReceipt.FileType fileType,
            byte[] file,
            String baseUrl
        ) {
            try {
                return new ExpenseReceiptEmail(new InternetAddress(to, true), receipt, fileType, file, baseUrl);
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
            return Email.bookerVariables(booker, event, registrationLink());
        }

        @Override
        public Map<String, EmailBody.Block> blocks() {
            return Map.of(
                "activities",
                EmailBody.Block.list(
                    participants
                        .stream()
                        .map(r ->
                            "%s %s : %s, à %s".formatted(
                                r.getParticipant().getFirstName(),
                                r.getParticipant().getLastName(),
                                r.getActivity().getTitle(),
                                formatTime(r.getActivity().getStartTime())
                            )
                        )
                        .toList()
                ),
                "activitiesEn",
                EmailBody.Block.list(
                    participants
                        .stream()
                        .map(r ->
                            "%s %s: %s, at %s".formatted(
                                r.getParticipant().getFirstName(),
                                r.getParticipant().getLastName(),
                                r.getActivity().title(true),
                                formatTime(r.getActivity().getStartTime())
                            )
                        )
                        .toList()
                )
            );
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            return Email.bookerVariables(booker, null, registrationLink());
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            return Email.bookerVariables(booker, event, registrationLink());
        }

        @Override
        public Map<String, EmailBody.Block> blocks() {
            var blocks = new HashMap<>(Email.participantBlocks(participants));
            Email.calendarBlock(event, participants, booker, baseUrl).ifPresent(block -> blocks.put("calendar", block));
            return blocks;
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            var variables = Email.bookerVariables(booker, event, registrationLink());
            variables.put("participant", Email.childLine(participant, false));
            variables.put("participantEn", Email.childLine(participant, true));
            return variables;
        }

        @Override
        public Map<String, EmailBody.Block> blocks() {
            return Email.calendarBlock(event, List.of(participant), booker, baseUrl)
                .map(block -> Map.of("calendar", block))
                .orElse(Map.of());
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            return Email.bookerVariables(booker, null, registrationLink());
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            return Email.bookerVariables(booker, event, registrationLink());
        }

        @Override
        public Map<String, EmailBody.Block> blocks() {
            return Email.participantBlocks(participants);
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
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        @Override
        public Map<String, String> variables() {
            var variables = Email.bookerVariables(booker, event, registrationLink());
            variables.put("deletionLink", deletionLink());
            variables.put("registrationDate", formatDateFr(bookerRegistrationTime()));
            variables.put("registrationDateEn", formatDateEn(bookerRegistrationTime()));
            variables.put("registrationTime", formatTime(bookerRegistrationTime()));
            return variables;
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

        @Override
        public Optional<String> bodyOverride() {
            return Optional.of(body);
        }

        public String bodyText() {
            return EmailTexts.substitute(body, variables()).strip();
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

        @Override
        public Optional<String> unsubscribeLink() {
            return Email.unsubscribeLinkOf(booker, baseUrl);
        }

        // the feedback form or the presence confirmation of the event, else the booker's page to manage their
        // children's registrations
        public String link() {
            var page = baseUrl + "/bookings/" + booker.getEmailSignature();
            if (event == null) {
                return page;
            }
            return switch (type) {
                case BOOKER_FEEDBACK -> page + "/feedback/" + event.getId();
                case BOOKER_ATTENDANCE -> page + "/attendance/" + event.getId();
                default -> page;
            };
        }

        @Override
        public Map<String, String> variables() {
            return Email.bookerVariables(booker, event, link());
        }

        @Override
        public Optional<String> subjectOverride() {
            return Optional.of(EmailTexts.substitute(subject, variables()));
        }

        @Override
        public Optional<String> bodyOverride() {
            return Optional.of(body);
        }

        public String bodyText() {
            return EmailTexts.substitute(body, variables()).strip();
        }
    }

    // a file attached to an email
    public record Attachment(String fileName, String contentType, byte[] content) {
        // the content id of the QR code shown in the email (`{qrCode}` block), also attached as a file
        public static final String QR_CODE_CONTENT_ID = "qrcode";

        static Attachment qrCode(byte[] content) {
            return new Attachment("qrCode.jpg", "image/jpeg", content);
        }

        public boolean isQrCode() {
            return fileName.equals("qrCode.jpg");
        }

        @Override
        public String toString() {
            // the logs (no-op sender) show the file, never its bytes
            return "Attachment[" + fileName + ", " + contentType + ", " + content.length + " bytes]";
        }
    }

    /**
     * The receipt of an expense sent by a volunteer from their space, emailed to the team with the photo or PDF
     * attached: the site keeps the expense (amount, date, status) but never the receipt itself.
     * The values are copied when sending (no lazy entity).
     */
    public record ExpenseReceiptEmail(
        InternetAddress to,
        Receipt receipt,
        ExpenseReceipt.FileType fileType,
        byte[] file,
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
            return EmailType.EXPENSE_RECEIPT;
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
            return Optional.of(
                new Attachment("recu-" + receipt.id() + "." + fileType.extension(), fileType.contentType(), file)
            );
        }
    }

    record EmailToSend(
        InternetAddress to,
        String subject,
        String plainText,
        String html,
        Optional<Attachment> attachment,
        Optional<String> unsubscribeLink
    ) {
        EmailToSend(
            InternetAddress to,
            String subject,
            String plainText,
            String html,
            Optional<Attachment> attachment
        ) {
            this(to, subject, plainText, html, attachment, Optional.empty());
        }
    }
}
