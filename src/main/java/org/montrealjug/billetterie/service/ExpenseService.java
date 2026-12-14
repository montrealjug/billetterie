// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.ExpenseReceiptEmail;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.entity.ExpenseReceipt.FileType;
import org.montrealjug.billetterie.entity.ExpenseReceipt.Status;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ExpenseReceiptRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The expenses of the volunteers, sent from the volunteer space with the photo (or PDF) of the complete receipt,
 * approved or rejected by an admin, then reimbursed by an organizer.
 * The receipt is never kept by the site: it is emailed, attached, to the team's inbox when the expense is sent.
 * It is still checked by its content (OWASP File Upload cheat sheet): a known type recognized by its first bytes,
 * and a maximum size.
 */
@Service
public class ExpenseService {

    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    static final BigDecimal MAX_AMOUNT = new BigDecimal("5000.00");
    static final int MAX_DESCRIPTION = 300;
    static final int MAX_REASON = 1000;
    static final int MAX_REIMBURSED_BY = 100;
    // each receipt is emailed to the team: a volunteer can't flood its inbox
    static final int MAX_RECEIPTS_PER_DAY = 20;
    // the receipts of the last year only
    static final int MAX_AGE_DAYS = 366;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExpenseReceiptRepository receiptRepository;
    private final EventRepository eventRepository;
    private final EmailService emailService;
    // the team's inbox: the receipts are emailed there, never kept by the site
    private final String receiptsEmail;
    private final Clock clock;

    @Autowired
    public ExpenseService(
        ExpenseReceiptRepository receiptRepository,
        EventRepository eventRepository,
        EmailService emailService,
        @Value("${app.expenses.receipts-email:quebec@devoxx4kids.org}") String receiptsEmail
    ) {
        this(receiptRepository, eventRepository, emailService, receiptsEmail, Clock.system(Event.ZONE));
    }

    ExpenseService(
        ExpenseReceiptRepository receiptRepository,
        EventRepository eventRepository,
        EmailService emailService,
        String receiptsEmail,
        Clock clock
    ) {
        this.receiptRepository = receiptRepository;
        this.eventRepository = eventRepository;
        this.emailService = emailService;
        this.receiptsEmail = receiptsEmail;
        this.clock = clock;
    }

    public String receiptsEmail() {
        return receiptsEmail;
    }

    public static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.CANADA_FRENCH).format(amount);
    }

    public record Submission(
        BigDecimal amount,
        String description,
        LocalDate purchaseDate,
        Long eventId,
        byte[] content
    ) {}

    /**
     * Saves the expense of a volunteer, to be reviewed, and emails its receipt (attached) to the team's inbox.
     * The receipt is required, and never kept by the site.
     * @throws IllegalArgumentException with a message for the volunteer when something is missing or wrong
     * @throws IllegalStateException when the receipt could not be emailed (nothing is saved: the volunteer retries)
     */
    @Transactional
    public ExpenseReceipt submit(Volunteer volunteer, Submission submission, String baseUrl) {
        var amount = submission.amount();
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0 || amount.scale() > 2) {
            throw new IllegalArgumentException("Montant invalide / Invalid amount");
        }
        var description = submission.description() == null ? "" : submission.description().strip();
        if (description.isEmpty() || description.length() > MAX_DESCRIPTION) {
            throw new IllegalArgumentException(
                "Décrivez la dépense (" + MAX_DESCRIPTION + " caractères max.) / Describe the expense"
            );
        }
        var today = LocalDate.now(clock);
        var purchaseDate = submission.purchaseDate();
        if (
            purchaseDate == null || purchaseDate.isAfter(today) || purchaseDate.isBefore(today.minusDays(MAX_AGE_DAYS))
        ) {
            throw new IllegalArgumentException("Date du reçu invalide / Invalid receipt date");
        }
        if (
            receiptRepository.countByVolunteerIdAndCreationTimeAfter(
                volunteer.getId(),
                Instant.now(clock).minus(java.time.Duration.ofDays(1))
            ) >= MAX_RECEIPTS_PER_DAY
        ) {
            throw new IllegalArgumentException(
                "Trop de reçus envoyés aujourd'hui, réessayez demain / Too many receipts today, try again tomorrow"
            );
        }
        var content = submission.content();
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException(
                "Le reçu est obligatoire : ajoutez sa photo ou son PDF / The receipt is required: add its photo or PDF"
            );
        }
        if (content.length > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("Fichier trop gros (10 Mo max.) / File too big (10 MB max.)");
        }
        var fileType = FileType.detect(content).orElseThrow(() ->
            new IllegalArgumentException(
                "Envoyez une photo (JPEG, PNG, WebP) ou un PDF / Send a photo (JPEG, PNG, WebP) or a PDF"
            )
        );
        Event event =
            submission.eventId() == null
                ? null
                : eventRepository
                      .findById(submission.eventId())
                      .orElseThrow(() -> new IllegalArgumentException("Événement inconnu / Unknown event"));

        var receipt = new ExpenseReceipt();
        receipt.setVolunteer(volunteer);
        receipt.setEvent(event);
        receipt.setAmount(amount.setScale(2));
        receipt.setDescription(description);
        receipt.setPurchaseDate(purchaseDate);
        receipt.setFileType(fileType);
        receipt = receiptRepository.save(receipt);
        // emailed now, in this transaction: if it fails, nothing is saved and the volunteer is told to try again
        emailService.sendNow(Email.expenseReceipt(receiptsEmail, emailValues(receipt), fileType, content, baseUrl));
        return receipt;
    }

    private static ExpenseReceiptEmail.Receipt emailValues(ExpenseReceipt receipt) {
        var volunteer = receipt.getVolunteer();
        return new ExpenseReceiptEmail.Receipt(
            receipt.getId(),
            volunteer.getFirstName(),
            volunteer.getLastName(),
            volunteer.getEmail(),
            money(receipt.getAmount()),
            receipt.getDescription(),
            DATE.format(receipt.getPurchaseDate()),
            receipt.getEvent() == null ? null : receipt.getEvent().getTitle()
        );
    }

    @Transactional(readOnly = true)
    public List<ExpenseReceipt> receiptsOf(long volunteerId) {
        return receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteerId);
    }

    // what is left to do on the receipts of a volunteer
    public record ToHandle(long toReview, long toReimburse) {
        public boolean any() {
            return toReview > 0 || toReimburse > 0;
        }
    }

    // volunteer id -> receipts to review, and approved receipts to reimburse
    @Transactional(readOnly = true)
    public Map<Long, ToHandle> toHandleByVolunteer() {
        var counts = new HashMap<Long, ToHandle>();
        for (var row : receiptRepository.countToHandleByVolunteerAndStatus()) {
            var volunteerId = (Long) row[0];
            var count = (Long) row[2];
            var current = counts.getOrDefault(volunteerId, new ToHandle(0, 0));
            counts.put(
                volunteerId,
                row[1] == Status.PENDING
                    ? new ToHandle(current.toReview() + count, current.toReimburse())
                    : new ToHandle(current.toReview(), current.toReimburse() + count)
            );
        }
        return counts;
    }

    // all the receipts, oldest first, with their event: the Data page
    @Transactional(readOnly = true)
    public List<ExpenseReceipt> allReceipts() {
        return receiptRepository.findAllByOrderByPurchaseDateAsc();
    }

    @Transactional(readOnly = true)
    public ExpenseReceipt receipt(long receiptId) {
        return receiptRepository
            .findById(receiptId)
            .orElseThrow(() -> new EntityNotFoundException("Receipt not found"));
    }

    /** @throws IllegalStateException for a receipt already reimbursed */
    @Transactional
    public ExpenseReceipt approve(long receiptId, String reviewer) {
        var receipt = notReimbursed(receiptId);
        receipt.setStatus(Status.APPROVED);
        receipt.setRejectionReason(null);
        receipt.setReviewer(reviewer);
        receipt.setReviewTime(Instant.now(clock));
        return receiptRepository.save(receipt);
    }

    /**
     * @throws IllegalArgumentException without a reason
     * @throws IllegalStateException for a receipt already reimbursed
     */
    @Transactional
    public ExpenseReceipt reject(long receiptId, String reviewer, String reason) {
        var cleanReason = reason == null ? "" : reason.strip();
        if (cleanReason.isEmpty() || cleanReason.length() > MAX_REASON) {
            throw new IllegalArgumentException("Give the reason of the rejection (" + MAX_REASON + " characters max.)");
        }
        var receipt = notReimbursed(receiptId);
        receipt.setStatus(Status.REJECTED);
        receipt.setRejectionReason(cleanReason);
        receipt.setReviewer(reviewer);
        receipt.setReviewTime(Instant.now(clock));
        return receiptRepository.save(receipt);
    }

    /**
     * Records that an organizer paid back an approved expense.
     * @throws IllegalArgumentException without the name of the organizer
     * @throws IllegalStateException for a receipt not approved, or already reimbursed
     */
    @Transactional
    public ExpenseReceipt reimburse(long receiptId, String reimbursedBy) {
        var name = reimbursedBy == null ? "" : reimbursedBy.strip();
        if (name.isEmpty() || name.length() > MAX_REIMBURSED_BY) {
            throw new IllegalArgumentException("Who reimbursed it? (" + MAX_REIMBURSED_BY + " characters max.)");
        }
        var receipt = notReimbursed(receiptId);
        if (receipt.getStatus() != Status.APPROVED) {
            throw new IllegalStateException("Only an approved receipt can be reimbursed");
        }
        receipt.reimburse(name, Instant.now(clock));
        return receiptRepository.save(receipt);
    }

    private ExpenseReceipt notReimbursed(long receiptId) {
        var receipt = receipt(receiptId);
        if (receipt.isReimbursed()) {
            throw new IllegalStateException("This receipt was already reimbursed");
        }
        return receipt;
    }

    // the events a volunteer can attach an expense to: the recent ones, newest first
    @Transactional(readOnly = true)
    public List<Event> recentEvents() {
        return eventRepository.findAllByOrderByDateDescIdDesc().stream().limit(6).toList();
    }
}
