// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.montrealjug.billetterie.email.EmailModel;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.email.EmailTexts;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.entity.Participant;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

// lets the admins edit every email in full (subject, heading, body), with its variables and blocks (see `EmailBody`)
@Controller
@RequestMapping("/admin/email-templates")
public class EmailTemplatesController {

    // what each email is for, shown in the list
    static final Map<EmailType, String> DESCRIPTIONS = Map.ofEntries(
        Map.entry(
            EmailType.AFTER_REGISTRATION,
            "Sent when a new parent clicks Register: its button confirms their email and opens the page to register their children."
        ),
        Map.entry(
            EmailType.RETURNING_BOOKER,
            "Sent when a known parent clicks Register again: its button opens their page to register their children."
        ),
        Map.entry(EmailType.AFTER_BOOKING, "Booking confirmation."),
        Map.entry(
            EmailType.AFTER_PARTICIPANTS_CHANGES,
            "Sent when a booker changes their children's registrations (with the QR code)."
        ),
        Map.entry(EmailType.PARTICIPANT_UPGRADED, "Sent when a child moves from the waiting list to a seat."),
        Map.entry(EmailType.LAST_REMINDER, "Reminder sent to all bookers before the active event (Bookers page)."),
        Map.entry(EmailType.NO_PARTICIPANT_REMINDER, "Sent to recent bookers without registration (Bookers page)."),
        Map.entry(
            EmailType.VOLUNTEER_ALL,
            "Default message of « Contact all volunteers » (Volunteers page, editable before sending)."
        ),
        Map.entry(
            EmailType.VOLUNTEER_CHECKED_IN,
            "Default message of « Contact checked-in volunteers » (Volunteers page, editable before sending)."
        ),
        Map.entry(
            EmailType.VOLUNTEER_FEEDBACK,
            "Default message of « Volunteers' feedback » of an event: asks its volunteers to rate their workshop (editable before sending)."
        ),
        Map.entry(
            EmailType.VOLUNTEER_INVITATION,
            "Sent by « ✉ Invite » (Volunteers page): link to create the volunteer's account (valid 7 days, used once)."
        ),
        Map.entry(
            EmailType.VOLUNTEER_RECEIPT_REJECTED,
            "Default message when an admin rejects an expense receipt (Volunteers page, editable before sending)."
        ),
        Map.entry(
            EmailType.EXPENSE_RECEIPT,
            "Sent to the team when a volunteer sends an expense: its receipt (photo or PDF) is attached, the site never keeps it."
        ),
        Map.entry(
            EmailType.BOOKER_PROMOTION,
            "Default message of « Contact all bookers » (Bookers page): the active event is open, register your children (editable before sending)."
        ),
        Map.entry(
            EmailType.BOOKER_PARTICIPANTS,
            "Default message of « Contact participants » of an event (parents of the seated children, editable before sending)."
        ),
        Map.entry(
            EmailType.BOOKER_FEEDBACK,
            "Default message of « Parents' feedback » of an event: asks the parents of the children who came (checked in) to rate it (editable before sending)."
        ),
        Map.entry(
            EmailType.BOOKER_ATTENDANCE,
            "Default message of « Confirm » (Parents) of an event, a few days before: asks the parents of the seated children to confirm that they come (editable before sending)."
        ),
        Map.entry(
            EmailType.BOOKER_WAITING_LIST,
            "Default message of « Contact waiting list » of an event (parents of the waiting children, editable before sending)."
        )
    );

    private final EmailTemplateService emailTemplateService;
    private final EmailService emailService;
    private final EventRepository eventRepository;

    public EmailTemplatesController(
        EmailTemplateService emailTemplateService,
        EmailService emailService,
        EventRepository eventRepository
    ) {
        this.emailTemplateService = emailTemplateService;
        this.emailService = emailService;
        this.eventRepository = eventRepository;
    }

    public record TemplateRow(EmailType type, String label, String description, String subject, boolean customized) {}

    @GetMapping("")
    public String list(Model model) {
        var rows = Arrays.stream(EmailType.values())
            .filter(type -> type != EmailType.BOOKER_DIRECT)
            .map(type ->
                new TemplateRow(
                    type,
                    label(type),
                    DESCRIPTIONS.getOrDefault(type, ""),
                    emailTemplateService.effective(type).subject(),
                    emailTemplateService.isCustomized(type)
                )
            )
            .toList();
        model.addAttribute("rows", rows);
        return "email-templates-list";
    }

    @GetMapping("/{type}")
    public String edit(@PathVariable String type, @RequestParam(required = false) Boolean saved, Model model) {
        var emailType = emailType(type);
        model.addAttribute("type", emailType);
        model.addAttribute("label", label(emailType));
        model.addAttribute("description", DESCRIPTIONS.getOrDefault(emailType, ""));
        model.addAttribute("texts", emailTemplateService.effective(emailType));
        model.addAttribute("defaults", emailTemplateService.defaults(emailType));
        model.addAttribute("customized", emailTemplateService.isCustomized(emailType));
        model.addAttribute("saved", Boolean.TRUE.equals(saved));
        return "email-templates-edit";
    }

    @PostMapping("/{type}")
    public String save(
        @PathVariable String type,
        @RequestParam String subject,
        @RequestParam(defaultValue = "") String heading,
        @RequestParam(defaultValue = "") String body
    ) {
        var emailType = emailType(type);
        emailTemplateService.save(emailType, new EmailTexts(subject, heading, body));
        return "redirect:/admin/email-templates/" + emailType.name() + "?saved=true";
    }

    @PostMapping("/{type}/reset")
    public String reset(@PathVariable String type) {
        var emailType = emailType(type);
        emailTemplateService.reset(emailType);
        return "redirect:/admin/email-templates/" + emailType.name() + "?saved=true";
    }

    // renders the email with the (unsaved) texts of the form and sample data, shown in an iframe
    @PostMapping(value = "/{type}/preview", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> preview(
        @PathVariable String type,
        @RequestParam String subject,
        @RequestParam(defaultValue = "") String heading,
        @RequestParam(defaultValue = "") String body
    ) {
        var emailType = emailType(type);
        var texts = new EmailTexts(subject, heading, body);
        var preview = emailService.preview(sample(emailType, texts), texts);
        var subjectBanner =
            "<div style=\"font-family:sans-serif;font-size:13px;padding:8px 12px;background:#f3f4f6;border-bottom:1px solid #e5e7eb\">" +
            "<strong>Subject:</strong> " +
            org.springframework.web.util.HtmlUtils.htmlEscape(preview.subject()) +
            "</div>";
        return ResponseEntity.ok(subjectBanner + preview.html());
    }

    static String label(EmailType type) {
        var words = type.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static EmailType emailType(String type) {
        try {
            return EmailType.valueOf(type);
        } catch (IllegalArgumentException e) {
            throw new EntityNotFoundException("Unknown email type");
        }
    }

    // fictional data, never saved: only used to render the preview
    private Email sample(EmailType type, EmailTexts texts) {
        var event = eventRepository.findByActiveIsTrue().orElseGet(() -> {
            var fake = new Event();
            fake.setTitle("Atelier Devoxx4Kids");
            fake.setDate(LocalDate.now().plusDays(14));
            fake.setLocation("Montréal");
            return fake;
        });
        var booker = new Booker();
        booker.setFirstName("Julie");
        booker.setLastName("Exemple");
        booker.setEmail("julie.exemple@example.com");
        booker.setEmailSignature("preview");
        var child = new Participant();
        child.setFirstName("Léa");
        child.setLastName("Exemple");
        child.setYearOfBirth(LocalDate.now().getYear() - 8);
        child.setBooker(booker);
        var activity = new PresentationActivity(
            0L,
            "Atelier exemple / Sample workshop",
            "",
            12,
            4,
            1,
            0,
            List.of(),
            List.of(),
            Activity.RegistrationStatus.OPEN,
            LocalTime.of(10, 0),
            "",
            null
        );
        var registration = new PresentationActivityParticipant(activity, child);
        var baseUrl = "https://billetterie.example";
        var noQrCode = new byte[0];
        return switch (type) {
            case AFTER_BOOKING -> Email.afterBooking(booker, event, new TreeSet<>());
            case EXPENSE_RECEIPT -> Email.expenseReceipt(
                "quebec@devoxx4kids.org",
                new EmailModel.ExpenseReceiptEmail.Receipt(
                    42,
                    "Julie",
                    "Exemple",
                    "julie.exemple@example.com",
                    "42,50 $",
                    "Collations / Snacks",
                    "07/11/2026",
                    event.getTitle()
                ),
                ExpenseReceipt.FileType.JPEG,
                new byte[0],
                baseUrl
            );
            case AFTER_REGISTRATION -> Email.afterRegistration(booker, baseUrl);
            case AFTER_PARTICIPANTS_CHANGES -> Email.afterParticipantsChanges(
                booker,
                List.of(registration),
                event,
                baseUrl,
                noQrCode
            );
            case PARTICIPANT_UPGRADED -> Email.participantUpgraded(booker, registration, event, baseUrl, noQrCode);
            case RETURNING_BOOKER -> Email.returningBooker(booker, baseUrl);
            case LAST_REMINDER -> Email.lastReminder(booker, List.of(registration), event, baseUrl, noQrCode);
            case NO_PARTICIPANT_REMINDER -> {
                booker.setCreationTime(java.time.Instant.now());
                yield Email.noParticipantReminder(booker, event, baseUrl);
            }
            case
                VOLUNTEER_ALL,
                VOLUNTEER_CHECKED_IN,
                VOLUNTEER_FEEDBACK,
                VOLUNTEER_INVITATION,
                VOLUNTEER_RECEIPT_REJECTED -> {
                var volunteer = new Volunteer();
                volunteer.setFirstName("Julie");
                volunteer.setLastName("Exemple");
                volunteer.setEmail("julie.exemple@example.com");
                volunteer.setEmailSignature("preview");
                // the body is the default message of the popup
                yield switch (type) {
                    case VOLUNTEER_INVITATION -> Email.volunteerMessage(
                        type,
                        volunteer,
                        null,
                        texts.subject(),
                        texts.body(),
                        baseUrl,
                        "/volunteer-account/preview",
                        Map.of("username", volunteer.getEmail())
                    );
                    case VOLUNTEER_RECEIPT_REJECTED -> Email.volunteerMessage(
                        type,
                        volunteer,
                        event,
                        texts.subject(),
                        texts.body(),
                        baseUrl,
                        "/admin/volunteer-space/expenses",
                        Map.of(
                            "amount",
                            "42,50 $",
                            "description",
                            "Collations / Snacks",
                            "receiptDate",
                            "07/11/2026",
                            "reason",
                            "la photo ne montre que la ligne du relevé bancaire / the photo only shows the bank statement line"
                        )
                    );
                    default -> Email.volunteerMessage(type, volunteer, event, texts.subject(), texts.body(), baseUrl);
                };
            }
            case
                BOOKER_PARTICIPANTS,
                BOOKER_WAITING_LIST,
                BOOKER_FEEDBACK,
                BOOKER_ATTENDANCE,
                BOOKER_PROMOTION,
                BOOKER_DIRECT -> Email.bookerMessage(type, booker, event, texts.subject(), texts.body(), baseUrl);
        };
    }
}
