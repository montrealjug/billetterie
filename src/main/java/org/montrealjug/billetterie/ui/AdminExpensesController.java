// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.isBlank;

import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.Hibernate;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.email.EmailTexts;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.service.ExpenseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

// the admins review the expenses of the volunteers: look at the receipt, approve it or reject it (with an email)
@RestController
@RequestMapping("/admin")
public class AdminExpensesController {

    static final String EXPENSES_PAGE = "/admin/volunteer-space/expenses";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExpenseService expenseService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;

    public AdminExpensesController(
        ExpenseService expenseService,
        EmailService emailService,
        EmailTemplateService emailTemplateService
    ) {
        this.expenseService = expenseService;
        this.emailService = emailService;
        this.emailTemplateService = emailTemplateService;
    }

    // a receipt, for the review popup; `rejection` is the email to send when rejecting, `{reason}` still to replace
    public record ReceiptView(
        long id,
        String volunteer,
        boolean volunteerHasEmail,
        String amount,
        String description,
        String purchaseDate,
        String event,
        String status,
        String reason,
        String reviewer,
        // the receipt is not kept by the site: it was emailed there when the expense was sent
        String emailedTo,
        String fileType,
        String submitted,
        boolean toReimburse,
        String reimbursedBy,
        String reimbursedOn,
        Map<String, String> rejection
    ) {}

    @GetMapping("/volunteers/{volunteerId}/expenses")
    @Transactional(readOnly = true)
    public List<ReceiptView> receiptsOfVolunteer(@PathVariable long volunteerId) {
        var texts = emailTemplateService.effective(EmailType.VOLUNTEER_RECEIPT_REJECTED);
        return expenseService
            .receiptsOf(volunteerId)
            .stream()
            // what is left to do first: to review, then to reimburse
            .sorted((a, b) -> Integer.compare(rank(a), rank(b)))
            .map(receipt -> view(receipt, texts))
            .toList();
    }

    private static int rank(ExpenseReceipt receipt) {
        return receipt.isPending() ? 0 : receipt.isToReimburse() ? 1 : 2;
    }

    @PostMapping("/expenses/{receiptId}/approve")
    public ResponseEntity<?> approve(@PathVariable long receiptId, Principal principal) {
        try {
            return ResponseEntity.ok(view(expenseService.approve(receiptId, principal.getName()), EmailTexts.NONE));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
    }

    public record ReimburseRequest(String reimbursedBy) {}

    // an organizer paid back an approved expense: who (their first name, free text)
    @PostMapping("/expenses/{receiptId}/reimburse")
    public ResponseEntity<?> reimburse(@PathVariable long receiptId, @RequestBody ReimburseRequest reimburseRequest) {
        try {
            return ResponseEntity.ok(
                view(expenseService.reimburse(receiptId, reimburseRequest.reimbursedBy()), EmailTexts.NONE)
            );
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
    }

    public record RejectRequest(String reason, boolean sendEmail, String subject, String body) {}

    // rejects the receipt; with `sendEmail`, the volunteer receives the (edited) rejection email
    @PostMapping("/expenses/{receiptId}/reject")
    public ResponseEntity<?> reject(
        @PathVariable long receiptId,
        @RequestBody RejectRequest rejectRequest,
        Principal principal,
        HttpServletRequest request
    ) {
        if (rejectRequest.sendEmail() && (isBlank(rejectRequest.subject()) || isBlank(rejectRequest.body()))) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        ExpenseReceipt receipt;
        try {
            receipt = expenseService.reject(receiptId, principal.getName(), rejectRequest.reason());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
        // the email is written after this request (asynchronously): no lazy proxies in it
        var volunteer = (Volunteer) Hibernate.unproxy(receipt.getVolunteer());
        var event = (Event) Hibernate.unproxy(receipt.getEvent());
        var emailed = rejectRequest.sendEmail() && volunteer.hasEmail();
        if (emailed) {
            emailService.sendEmail(
                Email.volunteerMessage(
                    EmailType.VOLUNTEER_RECEIPT_REJECTED,
                    volunteer,
                    event,
                    rejectRequest.subject(),
                    rejectRequest.body(),
                    retrieveBaseUrl(request),
                    EXPENSES_PAGE,
                    variables(receipt)
                )
            );
        }
        return ResponseEntity.ok(Map.of("receipt", view(receipt, EmailTexts.NONE), "emailed", emailed));
    }

    // the values of the rejection email's `{variables}`
    static Map<String, String> variables(ExpenseReceipt receipt) {
        var variables = new HashMap<String, String>();
        variables.put("amount", ExpenseService.money(receipt.getAmount()));
        variables.put("description", receipt.getDescription());
        variables.put("receiptDate", DATE.format(receipt.getPurchaseDate()));
        variables.put("reason", receipt.getRejectionReason() == null ? "" : receipt.getRejectionReason());
        return variables;
    }

    private ReceiptView view(ExpenseReceipt receipt, EmailTexts rejectionTexts) {
        var volunteer = receipt.getVolunteer();
        var variables = new HashMap<>(
            Email.variablesOf(volunteer.getFirstName(), volunteer.getLastName(), receipt.getEvent())
        );
        variables.putAll(variables(receipt));
        // the reason is typed in the popup
        variables.remove("reason");
        var texts = rejectionTexts.withVariables(variables);
        return new ReceiptView(
            receipt.getId(),
            volunteer.getFullName(),
            volunteer.hasEmail(),
            variables.get("amount"),
            receipt.getDescription(),
            variables.get("receiptDate"),
            receipt.getEvent() == null ? null : receipt.getEvent().getTitle(),
            receipt.getStatus().name(),
            receipt.getRejectionReason(),
            receipt.getReviewer(),
            expenseService.receiptsEmail(),
            receipt.getFileType().isImage() ? "photo" : "PDF",
            DATE.format(receipt.getCreationTime().atZone(Event.ZONE)),
            receipt.isToReimburse(),
            receipt.getReimbursedBy(),
            receipt.isReimbursed() ? DATE.format(receipt.getReimbursedTime().atZone(Event.ZONE)) : null,
            Map.of("subject", texts.subject(), "body", texts.body())
        );
    }
}
