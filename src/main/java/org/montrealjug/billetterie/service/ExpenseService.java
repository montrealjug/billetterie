// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.ExpenseReceiptEmail;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.entity.ExpenseReceipt.FileType;
import org.montrealjug.billetterie.entity.ExpenseReceipt.Status;
import org.montrealjug.billetterie.entity.ReceiptFile;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ExpenseReceiptRepository;
import org.montrealjug.billetterie.repository.ReceiptFileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The expenses of the volunteers: a photo (or PDF) of the complete receipt, sent from the volunteer space,
 * approved or rejected by an admin. The files are checked by their content (OWASP File Upload cheat sheet):
 * a known type recognized by its first bytes, a maximum size, stored in the database, never run nor shown as html.
 */
@Service
public class ExpenseService {

    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    static final BigDecimal MAX_AMOUNT = new BigDecimal("5000.00");
    static final int MAX_DESCRIPTION = 300;
    static final int MAX_REASON = 1000;
    // the receipts of the last year only
    static final int MAX_AGE_DAYS = 366;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExpenseReceiptRepository receiptRepository;
    private final ReceiptFileRepository fileRepository;
    private final EventRepository eventRepository;
    private final EmailService emailService;
    // the team's inbox: the PDF receipts are emailed there, never kept by the site
    private final String receiptsEmail;
    private final Clock clock;

    @Autowired
    public ExpenseService(
        ExpenseReceiptRepository receiptRepository,
        ReceiptFileRepository fileRepository,
        EventRepository eventRepository,
        EmailService emailService,
        @Value("${app.expenses.receipts-email:quebec@devoxx4kids.org}") String receiptsEmail
    ) {
        this(receiptRepository, fileRepository, eventRepository, emailService, receiptsEmail, Clock.system(Event.ZONE));
    }

    ExpenseService(
        ExpenseReceiptRepository receiptRepository,
        ReceiptFileRepository fileRepository,
        EventRepository eventRepository,
        EmailService emailService,
        String receiptsEmail,
        Clock clock
    ) {
        this.receiptRepository = receiptRepository;
        this.fileRepository = fileRepository;
        this.eventRepository = eventRepository;
        this.emailService = emailService;
        this.receiptsEmail = receiptsEmail;
        this.clock = clock;
    }

    public String receiptsEmail() {
        return receiptsEmail;
    }

    public record Submission(
        BigDecimal amount,
        String description,
        LocalDate purchaseDate,
        Long eventId,
        byte[] content
    ) {}

    /**
     * Saves the expense of a volunteer, to be reviewed.
     * A PDF is emailed to the team's inbox, with the expense, and not kept; a photo is kept for the review page.
     * @throws IllegalArgumentException with a message for the volunteer when something is missing or wrong
     * @throws IllegalStateException when the PDF could not be emailed (nothing is saved)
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
        var content = submission.content();
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Ajoutez la photo du reçu / Add the photo of the receipt");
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
        if (fileType == FileType.PDF) {
            // emailed now: if it fails, nothing is saved and the volunteer is told to try again
            emailService.sendNow(Email.expenseReceipt(receiptsEmail, emailValues(receipt), content, baseUrl));
        } else {
            fileRepository.save(new ReceiptFile(receipt, content));
        }
        return receipt;
    }

    private static ExpenseReceiptEmail.Receipt emailValues(ExpenseReceipt receipt) {
        var volunteer = receipt.getVolunteer();
        return new ExpenseReceiptEmail.Receipt(
            receipt.getId(),
            volunteer.getFirstName(),
            volunteer.getLastName(),
            volunteer.getEmail(),
            NumberFormat.getCurrencyInstance(Locale.CANADA_FRENCH).format(receipt.getAmount()),
            receipt.getDescription(),
            DATE.format(receipt.getPurchaseDate()),
            receipt.getEvent() == null ? null : receipt.getEvent().getTitle()
        );
    }

    @Transactional(readOnly = true)
    public List<ExpenseReceipt> receiptsOf(long volunteerId) {
        return receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteerId);
    }

    // volunteer id -> number of receipts to review
    @Transactional(readOnly = true)
    public Map<Long, Long> pendingCountsByVolunteer() {
        return receiptRepository
            .countPendingByVolunteer()
            .stream()
            .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
    }

    @Transactional(readOnly = true)
    public ExpenseReceipt receipt(long receiptId) {
        return receiptRepository
            .findById(receiptId)
            .orElseThrow(() -> new EntityNotFoundException("Receipt not found"));
    }

    public record File(FileType type, byte[] content, String name) {}

    // the file of a receipt, if it belongs to `ownerId` (null: any owner, for the admins)
    @Transactional(readOnly = true)
    public Optional<File> file(long receiptId, Long ownerId) {
        return receiptRepository
            .findById(receiptId)
            .filter(receipt -> ownerId == null || ownerId.equals(receipt.getVolunteer().getId()))
            .flatMap(receipt ->
                fileRepository
                    .findById(receipt.getId())
                    .map(file ->
                        new File(
                            receipt.getFileType(),
                            file.getContent(),
                            "receipt-" + receipt.getId() + "." + receipt.getFileType().extension()
                        )
                    )
            );
    }

    @Transactional
    public ExpenseReceipt approve(long receiptId, String reviewer) {
        var receipt = receipt(receiptId);
        receipt.setStatus(Status.APPROVED);
        receipt.setRejectionReason(null);
        receipt.setReviewer(reviewer);
        receipt.setReviewTime(Instant.now(clock));
        return receiptRepository.save(receipt);
    }

    @Transactional
    public ExpenseReceipt reject(long receiptId, String reviewer, String reason) {
        var cleanReason = reason == null ? "" : reason.strip();
        if (cleanReason.isEmpty() || cleanReason.length() > MAX_REASON) {
            throw new IllegalArgumentException("Give the reason of the rejection (" + MAX_REASON + " characters max.)");
        }
        var receipt = receipt(receiptId);
        receipt.setStatus(Status.REJECTED);
        receipt.setRejectionReason(cleanReason);
        receipt.setReviewer(reviewer);
        receipt.setReviewTime(Instant.now(clock));
        return receiptRepository.save(receipt);
    }

    // the events a volunteer can attach an expense to: the recent ones, newest first
    @Transactional(readOnly = true)
    public List<Event> recentEvents() {
        return eventRepository.findAllByOrderByDateDescIdDesc().stream().limit(6).toList();
    }
}
