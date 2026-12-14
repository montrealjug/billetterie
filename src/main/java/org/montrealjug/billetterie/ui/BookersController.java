// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.isBlank;
import static org.montrealjug.billetterie.ui.Utils.toPresentationActivityParticipants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.montrealjug.billetterie.email.EmailModel;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.email.EmailTexts;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.exception.RedirectableNotFoundException;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.ParticipantNoteService;
import org.montrealjug.billetterie.service.QrCodeService;
import org.montrealjug.billetterie.service.SignatureService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("admin/bookers")
public class BookersController {

    // the events take place in Montréal
    private static final ZoneId EVENT_ZONE = Event.ZONE;

    private final BookerRepository bookerRepository;
    private final SignatureService signatureService;
    private final EventRepository eventRepository;
    private final ActivityParticipantRepository activityParticipantRepository;
    private final QrCodeService qrCodeService;
    private final EmailService emailService;

    private final ParticipantNoteService participantNoteService;
    private final EmailTemplateService emailTemplateService;

    public BookersController(
        BookerRepository bookerRepository,
        SignatureService signatureService,
        EventRepository eventRepository,
        ActivityParticipantRepository activityParticipantRepository,
        EmailService emailService,
        QrCodeService qrCodeService,
        ParticipantNoteService participantNoteService,
        EmailTemplateService emailTemplateService
    ) {
        this.participantNoteService = participantNoteService;
        this.emailTemplateService = emailTemplateService;
        this.bookerRepository = bookerRepository;
        this.qrCodeService = qrCodeService;
        this.emailService = emailService;
        this.signatureService = signatureService;
        this.eventRepository = eventRepository;
        this.activityParticipantRepository = activityParticipantRepository;
    }

    @GetMapping("")
    public String bookers(
        Model model,
        @RequestParam(defaultValue = "false") boolean activeEventOnly,
        @RequestParam(defaultValue = "false") boolean noShowOnly,
        @RequestParam(defaultValue = "false") boolean blacklistedOnly,
        @RequestParam(defaultValue = "false") boolean withoutChildOnly
    ) {
        Optional<Event> activeEvent = eventRepository.findByActiveIsTrue();
        // the bookers who left their email for the active event but have no child registered to it
        var withoutChildEmails = activeEvent
            .map(this::recentBookersWithoutParticipants)
            .orElse(List.of())
            .stream()
            .map(Booker::getEmail)
            .collect(Collectors.toSet());
        // the newest first
        var bookers = StreamSupport.stream(bookerRepository.findAll().spliterator(), false)
            .filter(booker -> !blacklistedOnly || booker.isBlacklisted())
            .filter(booker -> !withoutChildOnly || withoutChildEmails.contains(booker.getEmail()))
            .sorted(NEWEST_FIRST)
            .toList();
        var blacklistedEmails = bookers
            .stream()
            .filter(Booker::isBlacklisted)
            .map(Booker::getEmail)
            .collect(Collectors.toSet());
        // unsubscribed from the announcements (link at the bottom of the emails)
        var unsubscribedEmails = bookers
            .stream()
            .filter(Booker::isUnsubscribed)
            .map(Booker::getEmail)
            .collect(Collectors.toSet());
        List<Event> events = activeEventOnly
            ? activeEvent.stream().toList()
            : StreamSupport.stream(eventRepository.findAll().spliterator(), false).toList();
        List<PresentationBookerWithParticipants> presentationBookers;
        presentationBookers = bookers
            .stream()
            .map(booker ->
                new PresentationBookerWithParticipants(
                    booker.getFirstName(),
                    booker.getLastName(),
                    booker.getEmail(),
                    booker.getEmailSignature(),
                    events
                        .stream()
                        .collect(
                            Collectors.toMap(
                                event -> event,
                                event ->
                                    activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                                        event.getId(),
                                        booker.getEmail()
                                    )
                            )
                        )
                )
            )
            .filter(
                booker ->
                    !activeEventOnly ||
                    booker
                        .participants()
                        .values()
                        .stream()
                        .anyMatch(p -> !p.isEmpty())
            )
            .filter(booker -> !noShowOnly || isNoShow(booker))
            .toList();

        model.addAttribute("bookerList", presentationBookers);
        model.addAttribute("allEvents", events);
        model.addAttribute("activeEvent", activeEvent.orElse(null));
        model.addAttribute("activeEventOnly", activeEventOnly);
        model.addAttribute("noShowOnly", noShowOnly);
        model.addAttribute("blacklistedOnly", blacklistedOnly);
        model.addAttribute("blacklistedEmails", blacklistedEmails);
        model.addAttribute("unsubscribedEmails", unsubscribedEmails);
        model.addAttribute("withoutChildOnly", withoutChildOnly);
        model.addAttribute("withoutChildEmails", withoutChildEmails);
        // one ⚠️ per alert reported by a volunteer and not handled yet
        model.addAttribute("openAlerts", participantNoteService.openAlertsByBooker());
        // the sendings to the parents, in the order of the workflow (the same numbers as on the Events page)
        model.addAttribute("sendings", parentSendings(activeEvent));
        model.addAttribute("throttlePerMinute", emailService.throttlePerMinute());

        return "bookers-list";
    }

    public record BlacklistRequest(boolean blacklisted) {}

    // a blacklisted booker can't register children anymore (see `RegistrationController`)
    @PutMapping("/{email}/blacklist")
    public ResponseEntity<Map<String, Boolean>> blacklist(
        @PathVariable String email,
        @RequestBody BlacklistRequest blacklistRequest
    ) {
        var booker = bookerRepository
            .findById(email)
            .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
        booker.setBlacklisted(blacklistRequest.blacklisted());
        bookerRepository.save(booker);
        return ResponseEntity.ok(Map.of("blacklisted", booker.isBlacklisted()));
    }

    // the comments and alerts of the volunteers about the booker's children
    @GetMapping(value = "/{email}/notes", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<NoteView> notes(@PathVariable String email) {
        return participantNoteService.notesOfBooker(email).stream().map(NoteView::of).toList();
    }

    // a booker who had at least one child with a seat (not on the waiting list) to an event that already took place,
    // but none of their children were ever checked in to those events
    static boolean isNoShow(PresentationBookerWithParticipants booker) {
        var registrations = registrationsToPastEvents(booker);
        return (
            registrations.stream().anyMatch(registration -> !isWaiting(registration)) &&
            registrations.stream().allMatch(registration -> registration.getCheckInTime() == null)
        );
    }

    // check-ins of a booker's children to events that already took place (same scope as `isNoShow`):
    // `checkedIn` counts every checked-in child (a waiting child may get a seat on the day),
    // `notCheckedIn` only counts children who had a seat (being on the waiting list is not a no-show)
    public record CheckInStats(long checkedIn, long notCheckedIn) {}

    public static CheckInStats checkInStats(PresentationBookerWithParticipants booker) {
        var registrations = registrationsToPastEvents(booker);
        var checkedIn = registrations
            .stream()
            .filter(registration -> registration.getCheckInTime() != null)
            .count();
        var notCheckedIn = registrations
            .stream()
            .filter(registration -> registration.getCheckInTime() == null && !isWaiting(registration))
            .count();
        return new CheckInStats(checkedIn, notCheckedIn);
    }

    private static List<ActivityParticipant> registrationsToPastEvents(PresentationBookerWithParticipants booker) {
        var today = LocalDate.now(EVENT_ZONE);
        return booker
            .participants()
            .entrySet()
            .stream()
            .filter(entry -> entry.getKey().getDate() != null && !entry.getKey().getDate().isAfter(today))
            .flatMap(entry -> entry.getValue().stream())
            .toList();
    }

    public static boolean isWaiting(ActivityParticipant activityParticipant) {
        return !activityParticipant.getActivity().getNonWaitingParticipants().contains(activityParticipant);
    }

    @PostMapping("")
    public ResponseEntity<Void> addBooker(@Valid PresentationBooker booker, Model model) throws Exception {
        Booker bookerEntity = new Booker();

        String email = booker.email().toLowerCase();

        if (bookerRepository.existsById(email)) {
            throw new RuntimeException("User with this email already exists");
        }

        bookerEntity.setEmail(email);
        bookerEntity.setFirstName(booker.firstName());
        bookerEntity.setLastName(booker.lastName());
        bookerEntity.setValidationTime(Instant.now());
        bookerEntity.setEmailSignature(signatureService.signAndTrim(email));

        bookerRepository.save(bookerEntity);

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/bookers")).build();
    }

    @GetMapping("add-booker")
    public String showAddBookerPage() {
        return "bookers-create-update";
    }

    @GetMapping("{email}")
    public String showUpdateBookerPage(Model model, @PathVariable String email) {
        Optional<Booker> optionalBooker = this.bookerRepository.findById(email);

        if (optionalBooker.isEmpty()) {
            throw new EntityNotFoundException("Booker with email " + email + " not found", "bookers-create-update");
        }

        Booker booker = optionalBooker.get();
        PresentationBooker presentationBooker = new PresentationBooker(
            booker.getFirstName(),
            booker.getLastName(),
            booker.getEmail()
        );
        model.addAttribute("booker", presentationBooker);

        return "bookers-create-update";
    }

    // the email of a sending popup: its subject and body as the admin left them, sent slowly or not
    public record BulkEmailRequest(String subject, String body, Boolean throttled, Boolean includeNoShows) {
        boolean isThrottled() {
            return Boolean.TRUE.equals(throttled);
        }

        // the texts of the popup, on the heading of the email type; null: the type's own texts
        EmailTexts texts(EmailTexts typeTexts) {
            return isBlank(subject) || isBlank(body) ? null : new EmailTexts(subject, typeTexts.heading(), body);
        }
    }

    // the last reminder to the bookers with children registered to the active event (their list and QR code)
    @PostMapping("/sendReminderEmail")
    public ResponseEntity<Map<String, Integer>> sendReminderEmail(
        @RequestBody(required = false) BulkEmailRequest emailRequest,
        HttpServletRequest request
    ) {
        var activeEvent = eventRepository.findByActiveIsTrue();
        if (activeEvent.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", 0));
        }
        var event = activeEvent.get();
        var baseUrl = retrieveBaseUrl(request);
        var emails = new ArrayList<EmailModel.Email>();
        for (var booker : bookerRepository.findAll()) {
            var bookings = activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                event.getId(),
                booker.getEmail()
            );
            if (!bookings.isEmpty()) {
                emails.add(
                    EmailModel.Email.lastReminder(
                        booker,
                        toPresentationActivityParticipants(bookings),
                        event,
                        baseUrl,
                        qrCode(baseUrl + "/admin/bookings/" + booker.getEmailSignature())
                    )
                );
            }
        }
        send(emails, EmailType.LAST_REMINDER, emailRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }

    // bookers who registered their email since the previous event, but no participant to the active event
    @PostMapping("/sendNoParticipantReminderEmail")
    public ResponseEntity<Map<String, Integer>> sendNoParticipantReminderEmail(
        @RequestBody(required = false) BulkEmailRequest emailRequest,
        HttpServletRequest request
    ) {
        var activeEvent = eventRepository.findByActiveIsTrue();
        if (activeEvent.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", 0));
        }
        var baseUrl = retrieveBaseUrl(request);
        var emails = withoutChildRecipients(activeEvent.get())
            .stream()
            .map(booker -> EmailModel.Email.noParticipantReminder(booker, activeEvent.get(), baseUrl))
            .toList();
        send(emails, EmailType.NO_PARTICIPANT_REMINDER, emailRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }

    // every booker but the blacklisted ones (with or without the ones who never came): the active event is open
    @PostMapping("/contactAllBookers")
    public ResponseEntity<Map<String, Object>> contactAllBookers(
        @RequestBody BulkEmailRequest emailRequest,
        HttpServletRequest request
    ) {
        if (isBlank(emailRequest.subject()) || isBlank(emailRequest.body())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var activeEvent = eventRepository.findByActiveIsTrue();
        if (activeEvent.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "There is no active event"));
        }
        return sendPromotion(
            promotionRecipients(!Boolean.FALSE.equals(emailRequest.includeNoShows()))
                .stream()
                // already announced with ① (the same email)
                .filter(booker -> !booker.isContactedFirstFor(activeEvent.get()))
                .toList(),
            activeEvent.get(),
            emailRequest,
            request
        );
    }

    // the bookers whose children never got a seat: contacted first, before everyone else (same email as above)
    @PostMapping("/contactNeverSeatedBookers")
    public ResponseEntity<Map<String, Object>> contactNeverSeatedBookers(
        @RequestBody BulkEmailRequest emailRequest,
        HttpServletRequest request
    ) {
        if (isBlank(emailRequest.subject()) || isBlank(emailRequest.body())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var activeEvent = eventRepository.findByActiveIsTrue();
        if (activeEvent.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "There is no active event"));
        }
        // once: the ones already contacted first for this event are skipped, and remembered for « ② all bookers »
        var recipients = neverSeatedRecipients()
            .stream()
            .filter(booker -> !booker.isContactedFirstFor(activeEvent.get()))
            .toList();
        recipients.forEach(booker -> booker.setFirstContactEventId(activeEvent.get().getId()));
        bookerRepository.saveAll(recipients);
        return sendPromotion(recipients, activeEvent.get(), emailRequest, request);
    }

    private ResponseEntity<Map<String, Object>> sendPromotion(
        List<Booker> recipients,
        Event activeEvent,
        BulkEmailRequest emailRequest,
        HttpServletRequest request
    ) {
        var baseUrl = retrieveBaseUrl(request);
        var emails = recipients
            .stream()
            .map(booker ->
                EmailModel.Email.bookerMessage(
                    EmailType.BOOKER_PROMOTION,
                    booker,
                    activeEvent,
                    emailRequest.subject(),
                    emailRequest.body(),
                    baseUrl
                )
            )
            .toList();
        emailService.sendEmails(emails, null, emailRequest.isThrottled());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }

    private void send(List<EmailModel.Email> emails, EmailType type, BulkEmailRequest emailRequest) {
        var texts = emailRequest == null ? null : emailRequest.texts(emailTemplateService.effective(type));
        emailService.sendEmails(emails, texts, emailRequest != null && emailRequest.isThrottled());
    }

    private byte[] qrCode(String content) {
        try {
            return qrCodeService.generateQrCode(content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The sendings to the parents for the active event, in the order of the workflow, with their number of recipients
     * and their default texts (the event's values filled in): ① the bookers who never got a seat, ② everyone, ③ the
     * bookers without child, ⑤ the last reminder. ④ (confirm the presence) and ⑥ (feedback) are sent from each event.
     * Shown on the Bookers page and on the active event of the Events page. `contactedFirst`: the parents who already
     * got ① for the active event, left out of ① and ② (the same email).
     */
    public record ParentSendings(
        int neverSeated,
        long contactedFirst,
        int promotion,
        long promotionNoShows,
        int withoutChild,
        long lastReminder,
        EmailTexts neverSeatedTexts,
        EmailTexts promotionTexts,
        EmailTexts withoutChildTexts,
        EmailTexts lastReminderTexts
    ) {}

    @Transactional(readOnly = true)
    public ParentSendings parentSendings(Optional<Event> activeEvent) {
        var eventVariables = EmailModel.Email.eventVariables(activeEvent.orElse(null));
        var promotionTexts = emailTemplateService.effective(EmailType.BOOKER_PROMOTION).withVariables(eventVariables);
        var events = StreamSupport.stream(eventRepository.findAll().spliterator(), false).toList();
        var allRecipients = promotionRecipients(true);
        var contactedFirst = activeEvent
            .map(event ->
                allRecipients
                    .stream()
                    .filter(booker -> booker.isContactedFirstFor(event))
                    .count()
            )
            .orElse(0L);
        var promotionRecipients = allRecipients
            .stream()
            .filter(booker -> activeEvent.isEmpty() || !booker.isContactedFirstFor(activeEvent.get()))
            .toList();
        return new ParentSendings(
            (int) neverSeatedRecipients()
                .stream()
                .filter(booker -> activeEvent.isEmpty() || !booker.isContactedFirstFor(activeEvent.get()))
                .count(),
            contactedFirst,
            promotionRecipients.size(),
            promotionRecipients
                .stream()
                .filter(booker -> isNoShow(withParticipants(booker, events)))
                .count(),
            activeEvent.map(this::withoutChildRecipients).orElse(List.of()).size(),
            // the bookers with children registered to the active event, seated or waiting (see `sendReminderEmail`)
            activeEvent
                .stream()
                .flatMap(event -> event.getActivities().stream())
                .flatMap(activity -> activity.getParticipants().stream())
                .map(registration -> registration.getParticipant().getBooker().getEmail())
                .distinct()
                .count(),
            // the same email as « contact all bookers »
            promotionTexts,
            promotionTexts,
            emailTemplateService.effective(EmailType.NO_PARTICIPANT_REMINDER).withVariables(eventVariables),
            emailTemplateService.effective(EmailType.LAST_REMINDER).withVariables(eventVariables)
        );
    }

    // ③ the bookers without child registered to the active event (see `recentBookersWithoutParticipants`), but the
    // unsubscribed ones
    List<Booker> withoutChildRecipients(Event activeEvent) {
        return recentBookersWithoutParticipants(activeEvent)
            .stream()
            .filter(booker -> !booker.isUnsubscribed())
            .toList();
    }

    // the newest bookers first (the oldest ones were created before the creation time existed: last)
    static final Comparator<Booker> NEWEST_FIRST = Comparator.comparing(
        Booker::getCreationTime,
        Comparator.nullsLast(Comparator.reverseOrder())
    );

    // the bookers to promote the active event to: never the blacklisted ones, nor the unsubscribed ones, nor the
    // addresses never confirmed (anyone can type someone else's address); the ones who never came, if asked. The ones without child registered to the
    // active event come first (they are the ones waiting for a seat), then the newest
    @Transactional(readOnly = true)
    List<Booker> promotionRecipients(boolean includeNoShows) {
        var events = StreamSupport.stream(eventRepository.findAll().spliterator(), false).toList();
        var withoutChild = eventRepository
            .findByActiveIsTrue()
            .map(this::recentBookersWithoutParticipants)
            .orElse(List.of())
            .stream()
            .map(Booker::getEmail)
            .collect(Collectors.toSet());
        return StreamSupport.stream(bookerRepository.findAll().spliterator(), false)
            .filter(booker -> !booker.isBlacklisted())
            .filter(booker -> !booker.isUnsubscribed())
            .filter(booker -> booker.getValidationTime() != null)
            .filter(booker -> includeNoShows || !isNoShow(withParticipants(booker, events)))
            .sorted(
                Comparator.comparing((Booker booker) -> !withoutChild.contains(booker.getEmail())).thenComparing(
                    NEWEST_FIRST
                )
            )
            .toList();
    }

    // the bookers to promote the active event to (see `promotionRecipients`) whose children never got a seat: always on
    // a waiting list, or never registered to a workshop. A child checked in counts as a seat (a waiting child may get
    // one on the day), and so does a seat to the active event. The ones who waited on a list first, then the newest
    @Transactional(readOnly = true)
    List<Booker> neverSeatedRecipients() {
        var seated = new java.util.HashSet<String>();
        var waited = new java.util.HashSet<String>();
        for (var event : eventRepository.findAll()) {
            for (var activity : event.getActivities()) {
                var nonWaiting = activity.getNonWaitingParticipants();
                for (var registration : activity.getParticipants()) {
                    var email = registration.getParticipant().getBooker().getEmail();
                    if (nonWaiting.contains(registration) || registration.getCheckInTime() != null) {
                        seated.add(email);
                    } else {
                        waited.add(email);
                    }
                }
            }
        }
        return promotionRecipients(true)
            .stream()
            .filter(booker -> !seated.contains(booker.getEmail()))
            .sorted(
                Comparator.comparing((Booker booker) -> !waited.contains(booker.getEmail())).thenComparing(NEWEST_FIRST)
            )
            .toList();
    }

    private PresentationBookerWithParticipants withParticipants(Booker booker, List<Event> events) {
        return new PresentationBookerWithParticipants(
            booker.getFirstName(),
            booker.getLastName(),
            booker.getEmail(),
            booker.getEmailSignature(),
            events
                .stream()
                .collect(
                    Collectors.toMap(
                        event -> event,
                        event ->
                            activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                                event.getId(),
                                booker.getEmail()
                            )
                    )
                )
        );
    }

    List<Booker> recentBookersWithoutParticipants(Event activeEvent) {
        var activeEventDate = Optional.ofNullable(activeEvent.getDate()).orElse(LocalDate.now(EVENT_ZONE));
        // "recent": registered after the day of the previous event (or any time if there is no previous event)
        var registeredSince = StreamSupport.stream(eventRepository.findAll().spliterator(), false)
            .filter(event -> event.getId() != activeEvent.getId())
            .map(Event::getDate)
            .filter(date -> date != null && date.isBefore(activeEventDate))
            .max(Comparator.naturalOrder())
            .map(previousEventDate -> previousEventDate.plusDays(1).atStartOfDay(EVENT_ZONE).toInstant())
            .orElse(Instant.MIN);
        return StreamSupport.stream(bookerRepository.findAll().spliterator(), false)
            // a blacklisted booker can't register children: no reminder
            .filter(booker -> !booker.isBlacklisted())
            .filter(booker -> !booker.getCreationTime().isBefore(registeredSince))
            .filter(booker ->
                activityParticipantRepository
                    .findAllActivityParticipantByEventIdAndBookerEmail(activeEvent.getId(), booker.getEmail())
                    .isEmpty()
            )
            .toList();
    }

    @PostMapping("{email}")
    public ResponseEntity<Void> updateBooker(@PathVariable String email, @Valid PresentationBooker presentationBooker) {
        Optional<Booker> optionalBooker = bookerRepository.findById(email);

        if (optionalBooker.isEmpty()) {
            throw new RedirectableNotFoundException(
                "Booker with email " + email + " not found",
                "/admin/bookers/" + email
            );
        }

        Booker booker = optionalBooker.get();

        booker.setFirstName(presentationBooker.firstName());
        booker.setLastName(presentationBooker.lastName());

        //         TODO allow changing user's email address (currently unable since email is the
        // primary key
        //         of Booker)

        //        String updatedEmail = presentationBooker.email();
        //        if (!email.equals(updatedEmail)) {
        //            if (bookerRepository.existsById(updatedEmail)) {
        //                throw new RuntimeException("User with this email already exists");
        //            }
        //
        //            booker.setEmail(updatedEmail);
        //            booker.setEmailSignature(signatureService.signAndTrim(updatedEmail));
        //            booker.setValidationTime(Instant.now());
        //        }

        bookerRepository.save(booker);

        // return to the new email as url path variable if changed
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/bookers")).build();
    }
}
