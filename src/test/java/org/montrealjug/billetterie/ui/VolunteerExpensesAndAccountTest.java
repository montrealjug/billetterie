// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailModel.ExpenseReceiptEmail;
import org.montrealjug.billetterie.email.EmailModel.VolunteerMessageEmail;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.ExpenseReceipt;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.repository.ExpenseReceiptRepository;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.montrealjug.billetterie.service.VolunteerForm;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

// a volunteer creates their account from an invitation, sends their expenses, and the admins review them
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VolunteerExpensesAndAccountTest {

    static final String PASSWORD = "atelier-robot-2026";
    // the first bytes of a JPEG and of a PNG: what the server checks
    static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0 };
    static final byte[] FAKE_IMAGE = "<script>alert('not a receipt')</script>".getBytes();

    @LocalServerPort
    int port;

    @Autowired
    VolunteerService volunteerService;

    @Autowired
    VolunteerRepository volunteerRepository;

    @Autowired
    ExpenseReceiptRepository receiptRepository;

    @MockitoSpyBean
    EmailService emailService;

    final List<Long> createdVolunteerIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        // the receipts are emailed when sent: no SMTP server in the tests
        org.mockito.Mockito.doNothing().when(emailService).sendNow(ArgumentMatchers.any());
    }

    @AfterEach
    void tearDown() {
        // the receipts go with their volunteer (on delete cascade)
        volunteerRepository.deleteAllById(createdVolunteerIds);
    }

    @Test
    void an_invited_volunteer_creates_their_account_once() {
        var volunteer = createVolunteer("invited@test.org", null);

        var link = invite(volunteer);
        var path = link.substring(link.indexOf("/volunteer-account/"));
        assertThat(given().get(path).then().statusCode(200).extract().asString()).contains("invited@test.org");

        // refused passwords: different, too common, too short
        assertThat(createAccount(path, PASSWORD, "something-else").statusCode()).isEqualTo(400);
        assertThat(createAccount(path, "password", "password").statusCode()).isEqualTo(400);
        assertThat(createAccount(path, "short", "short").statusCode()).isEqualTo(400);

        var created = createAccount(path, PASSWORD, PASSWORD);
        assertThat(created.statusCode()).isEqualTo(302);
        assertThat(created.header("Location")).endsWith("/admin/login?created");
        // the username is the email address
        assertThat(TestSessions.postLogin("invited@test.org", PASSWORD).header("Location")).endsWith(
            "/admin/volunteer-space"
        );
        // the link works once; an account can't be invited again
        assertThat(given().get(path).then().extract().statusCode()).isEqualTo(404);
        assertThat(createAccount(path, "another-password-1", "another-password-1").statusCode()).isEqualTo(404);
        given()
            .spec(admin())
            .post("/admin/volunteers/" + volunteer.getId() + "/invite")
            .then()
            .statusCode(409);
    }

    @Test
    void an_invitation_expires_and_is_replaced_by_a_new_one() {
        var volunteer = createVolunteer("expired@test.org", null);
        var first = invite(volunteer);
        var second = invite(volunteer);

        // only the last link works
        given()
            .get(first.substring(first.indexOf("/volunteer-account/")))
            .then()
            .statusCode(404);
        var path = second.substring(second.indexOf("/volunteer-account/"));
        given().get(path).then().statusCode(200);

        var stored = volunteerRepository.findById(volunteer.getId()).orElseThrow();
        // the token itself is never stored
        assertThat(stored.getAccountTokenHash())
            .hasSize(64)
            .doesNotContain(path.substring(path.lastIndexOf('/') + 1));
        stored.setAccountTokenExpiry(Instant.now().minusSeconds(1));
        volunteerRepository.save(stored);
        given().get(path).then().statusCode(404);
        given().get("/volunteer-account/unknown-token").then().statusCode(404);
    }

    @Test
    void an_invitation_stops_working_when_the_email_or_the_credentials_change() {
        var corrected = createVolunteer("typo@test.org", null);
        var oldLink = invite(corrected);
        volunteerService.save(corrected.getId(), VolunteerForm.of("Test", "typo", "fixed@test.org"));
        given()
            .get(oldLink.substring(oldLink.indexOf("/volunteer-account/")))
            .then()
            .statusCode(404);

        var manual = createVolunteer("manual@test.org", null);
        var link = invite(manual);
        volunteerService.save(
            manual.getId(),
            new VolunteerForm(
                "Test",
                "manual",
                "manual@test.org",
                Volunteer.Diet.NONE,
                null,
                null,
                "manual",
                PASSWORD,
                WorkshopType.ROBOTICS
            )
        );
        // the account set by the admin is kept
        assertThat(
            createAccount(
                link.substring(link.indexOf("/volunteer-account/")),
                "another-long-pass",
                "another-long-pass"
            ).statusCode()
        ).isEqualTo(404);
        assertThat(TestSessions.postLogin("manual", PASSWORD).header("Location")).endsWith("/admin/volunteer-space");
    }

    @Test
    void a_pdf_receipt_is_emailed_to_the_team_and_not_kept() {
        var volunteer = createVolunteer("receipt-pdf@test.org", "receipt-pdf");
        var pdf = "%PDF-1.7\n%%EOF".getBytes();

        sendReceipt(TestSessions.signIn("receipt-pdf", PASSWORD), "9.99", "Piles", pdf).then().statusCode(302);

        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId()).getFirst();
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService).sendNow(captor.capture());
        var email = (ExpenseReceiptEmail) captor.getValue();
        assertThat(email.to().getAddress()).isEqualTo("quebec@devoxx4kids.org");
        assertThat(email.receipt().amount()).contains("9,99");
        assertThat(email.receipt().volunteerEmail()).isEqualTo("receipt-pdf@test.org");
        assertThat(email.attachment()).hasValueSatisfying(attachment -> {
            assertThat(attachment.contentType()).isEqualTo("application/pdf");
            assertThat(attachment.content()).isEqualTo(pdf);
        });
        // the site keeps the expense to review it, never the receipt: there is no way to download it
        given()
            .spec(admin())
            .get("/admin/expenses/" + receipt.getId() + "/file")
            .then()
            .statusCode(404);
        var receipts = given()
            .spec(admin())
            .get("/admin/volunteers/" + volunteer.getId() + "/expenses")
            .then()
            .extract()
            .jsonPath();
        assertThat(receipts.getString("[0].emailedTo")).isEqualTo("quebec@devoxx4kids.org");
        assertThat(receipts.getString("[0].fileType")).isEqualTo("PDF");
    }

    @Test
    void a_pdf_that_could_not_be_emailed_is_not_saved() {
        var volunteer = createVolunteer("receipt-lost@test.org", "receipt-lost");
        org.mockito.Mockito.doThrow(new IllegalStateException("SMTP down"))
            .when(emailService)
            .sendNow(ArgumentMatchers.any());

        assertThat(
            sendReceipt(TestSessions.signIn("receipt-lost", PASSWORD), "5.00", "Piles", "%PDF-1.7".getBytes())
                .then()
                .statusCode(503)
                .extract()
                .asString()
        ).contains("réessayez");
        assertThat(receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId())).isEmpty();
    }

    @Test
    void a_volunteer_without_email_can_not_be_invited() {
        var volunteer = volunteerService.save(null, VolunteerForm.of("No", "Email", null));
        createdVolunteerIds.add(volunteer.getId());

        given()
            .spec(admin())
            .post("/admin/volunteers/" + volunteer.getId() + "/invite")
            .then()
            .statusCode(409);
    }

    @Test
    void a_volunteer_sends_a_receipt_and_an_admin_approves_it() {
        var volunteer = createVolunteer("receipt-ok@test.org", "receipt-ok");
        var session = TestSessions.signIn("receipt-ok", PASSWORD);

        sendReceipt(session, "12.50", "Collations", JPEG).then().statusCode(302);

        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId()).getFirst();
        assertThat(receipt.getStatus()).isEqualTo(ExpenseReceipt.Status.PENDING);
        assertThat(
            given().spec(session).get("/admin/volunteer-space/expenses").then().statusCode(200).extract().asString()
        )
            .contains("Collations")
            .contains("TVQ");
        // a photo is emailed too, with its checked type, and never kept
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService).sendNow(captor.capture());
        assertThat(captor.getValue().attachment()).hasValueSatisfying(attachment -> {
            assertThat(attachment.contentType()).isEqualTo("image/jpeg");
            assertThat(attachment.fileName()).endsWith(".jpg");
        });
        var admin = admin();
        given()
            .spec(session)
            .get("/admin/volunteer-space/expenses/" + receipt.getId() + "/file")
            .then()
            .statusCode(404);
        // the list shows the volunteers with receipts to review
        assertThat(
            given()
                .spec(admin)
                .get("/admin/volunteers?pendingReceiptsOnly=true")
                .then()
                .statusCode(200)
                .extract()
                .asString()
        ).contains("receipt-ok@test.org");
        var receipts = given()
            .spec(admin)
            .get("/admin/volunteers/" + volunteer.getId() + "/expenses")
            .then()
            .statusCode(200)
            .extract()
            .jsonPath();
        assertThat(receipts.getString("[0].status")).isEqualTo("PENDING");
        assertThat(receipts.getString("[0].rejection.body")).contains("Collations").contains("{reason}");

        given()
            .spec(admin)
            .post("/admin/expenses/" + receipt.getId() + "/approve")
            .then()
            .statusCode(200);

        assertThat(receiptRepository.findById(receipt.getId()).orElseThrow().getStatus()).isEqualTo(
            ExpenseReceipt.Status.APPROVED
        );
        // approved: still to handle, now to reimburse
        assertThat(given().spec(admin).get("/admin/volunteers?pendingReceiptsOnly=true").then().extract().asString())
            .contains("receipt-ok@test.org")
            .contains("1 to reimburse");

        // the name of the organizer who reimbursed it is required
        reimburse(admin, receipt.getId(), "  ").then().statusCode(400);
        reimburse(admin, receipt.getId(), "Romain")
            .then()
            .statusCode(200)
            .body("reimbursedBy", org.hamcrest.Matchers.is("Romain"));

        var stored = receiptRepository.findById(receipt.getId()).orElseThrow();
        assertThat(stored.isReimbursed()).isTrue();
        assertThat(stored.getReimbursedBy()).isEqualTo("Romain");
        assertThat(given().spec(session).get("/admin/volunteer-space/expenses").then().extract().asString()).contains(
            "Remboursé par Romain"
        );
        // reimbursed: nothing left to do, and it can't be reviewed again
        assertThat(
            given().spec(admin).get("/admin/volunteers?pendingReceiptsOnly=true").then().extract().asString()
        ).doesNotContain("receipt-ok@test.org");
        reimburse(admin, receipt.getId(), "Romain").then().statusCode(409);
        reject(admin, receipt.getId(), "too late", false).then().statusCode(409);
        // and it counts in the Data page
        assertThat(given().spec(admin).get("/admin/data").then().statusCode(200).extract().asString())
            .contains("Volunteers' expenses")
            .contains("Romain");
    }

    @Test
    void only_an_approved_receipt_is_reimbursed() {
        var volunteer = createVolunteer("receipt-early@test.org", "receipt-early");
        sendReceipt(TestSessions.signIn("receipt-early", PASSWORD), "4.00", "Ficelle", JPEG).then().statusCode(302);
        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId()).getFirst();

        reimburse(admin(), receipt.getId(), "Romain").then().statusCode(409);
        assertThat(receiptRepository.findById(receipt.getId()).orElseThrow().isReimbursed()).isFalse();
    }

    @Test
    void an_expense_without_its_receipt_is_refused() {
        var volunteer = createVolunteer("receipt-none@test.org", "receipt-none");

        assertThat(
            given()
                .spec(TestSessions.signIn("receipt-none", PASSWORD))
                .redirects()
                .follow(false)
                .multiPart("amount", "12.00")
                .multiPart("description", "Sans reçu")
                .multiPart("purchaseDate", LocalDate.now().toString())
                .post("/admin/volunteer-space/expenses")
                .then()
                .statusCode(400)
                .extract()
                .asString()
        ).contains("obligatoire");
        assertThat(receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId())).isEmpty();
        verify(emailService, never()).sendNow(ArgumentMatchers.any());
    }

    @Test
    void a_rejected_receipt_is_emailed_with_its_reason() {
        var volunteer = createVolunteer("receipt-ko@test.org", "receipt-ko");
        sendReceipt(TestSessions.signIn("receipt-ko", PASSWORD), "8.00", "Café", JPEG).then().statusCode(302);
        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId()).getFirst();
        var admin = admin();

        // a reason is required
        reject(admin, receipt.getId(), " ", false).then().statusCode(400);
        reject(admin, receipt.getId(), "only the bank statement line", true)
            .then()
            .statusCode(200)
            .body("emailed", org.hamcrest.Matchers.is(true));

        var stored = receiptRepository.findById(receipt.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(ExpenseReceipt.Status.REJECTED);
        assertThat(stored.getRejectionReason()).isEqualTo("only the bank statement line");
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(2000).atLeastOnce()).sendEmail(captor.capture());
        assertThat(captor.getAllValues())
            .filteredOn(email -> email.type() == EmailType.VOLUNTEER_RECEIPT_REJECTED)
            .singleElement()
            .satisfies(email -> {
                var message = (VolunteerMessageEmail) email;
                assertThat(message.to().getAddress()).isEqualTo("receipt-ko@test.org");
                assertThat(message.bodyText()).contains("Reason: only the bank statement line");
                assertThat(message.personalLink()).endsWith("/admin/volunteer-space/expenses");
            });
    }

    @Test
    void a_rejection_without_email_sends_nothing() {
        var volunteer = createVolunteer("receipt-silent@test.org", "receipt-silent");
        sendReceipt(TestSessions.signIn("receipt-silent", PASSWORD), "3.00", "Pain", JPEG).then().statusCode(302);
        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId()).getFirst();

        reject(admin(), receipt.getId(), "duplicate", false)
            .then()
            .statusCode(200)
            .body("emailed", org.hamcrest.Matchers.is(false));

        verify(emailService, after(500).never()).sendEmail(
            ArgumentMatchers.argThat(email -> email.type() == EmailType.VOLUNTEER_RECEIPT_REJECTED)
        );
    }

    @Test
    void a_file_that_is_not_a_photo_nor_a_pdf_is_refused() {
        var volunteer = createVolunteer("receipt-fake@test.org", "receipt-fake");
        var session = TestSessions.signIn("receipt-fake", PASSWORD);

        assertThat(
            sendReceipt(session, "5.00", "Fake", FAKE_IMAGE).then().statusCode(400).extract().asString()
        ).contains("JPEG, PNG, WebP");
        sendReceipt(session, "-5", "Negative", JPEG).then().statusCode(400);
        sendReceipt(session, "5.00", "   ", JPEG).then().statusCode(400);
        assertThat(receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(volunteer.getId())).isEmpty();
    }

    @Test
    void a_volunteer_only_sees_their_own_receipts() {
        var owner = createVolunteer("receipt-owner@test.org", "receipt-owner");
        createVolunteer("receipt-other@test.org", "receipt-other");
        sendReceipt(TestSessions.signIn("receipt-owner", PASSWORD), "20.00", "Private", JPEG).then().statusCode(302);
        var receipt = receiptRepository.findByVolunteerIdOrderByCreationTimeDesc(owner.getId()).getFirst();
        var other = TestSessions.signIn("receipt-other", PASSWORD);

        assertThat(
            given().spec(other).get("/admin/volunteer-space/expenses").then().extract().asString()
        ).doesNotContain("Private");
        // the admin endpoints are refused to the volunteers
        given()
            .spec(other)
            .redirects()
            .follow(false)
            .contentType(ContentType.JSON)
            .body(Map.of("reimbursedBy", "Me"))
            .post("/admin/expenses/" + receipt.getId() + "/reimburse")
            .then()
            .statusCode(302);
        given()
            .spec(other)
            .redirects()
            .follow(false)
            .post("/admin/expenses/" + receipt.getId() + "/approve")
            .then()
            .statusCode(302);
        assertThat(receiptRepository.findById(receipt.getId()).orElseThrow().getStatus()).isEqualTo(
            ExpenseReceipt.Status.PENDING
        );
    }

    private io.restassured.response.Response sendReceipt(
        RequestSpecification session,
        String amount,
        String description,
        byte[] file
    ) {
        return given()
            .spec(session)
            .redirects()
            .follow(false)
            .multiPart("amount", amount)
            .multiPart("description", description)
            .multiPart("purchaseDate", LocalDate.now().toString())
            .multiPart("file", "receipt.jpg", file, "image/jpeg")
            .post("/admin/volunteer-space/expenses");
    }

    private io.restassured.response.Response reimburse(
        RequestSpecification admin,
        long receiptId,
        String reimbursedBy
    ) {
        return given()
            .spec(admin)
            .contentType(ContentType.JSON)
            .body(Map.of("reimbursedBy", reimbursedBy))
            .post("/admin/expenses/" + receiptId + "/reimburse");
    }

    private io.restassured.response.Response reject(
        RequestSpecification admin,
        long receiptId,
        String reason,
        boolean sendEmail
    ) {
        return given()
            .spec(admin)
            .contentType(ContentType.JSON)
            .body(Map.of("reason", reason, "sendEmail", sendEmail, "subject", "Votre reçu", "body", "Reason: {reason}"))
            .post("/admin/expenses/" + receiptId + "/reject");
    }

    // invites the volunteer and returns the link of the email
    private String invite(Volunteer volunteer) {
        org.mockito.Mockito.clearInvocations(emailService);
        given()
            .spec(admin())
            .post("/admin/volunteers/" + volunteer.getId() + "/invite")
            .then()
            .statusCode(201);
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(2000)).sendEmail(captor.capture());
        var email = (VolunteerMessageEmail) captor.getValue();
        assertThat(email.type()).isEqualTo(EmailType.VOLUNTEER_INVITATION);
        assertThat(email.bodyText()).contains(volunteer.getEmail());
        return email.personalLink();
    }

    private io.restassured.response.ExtractableResponse<io.restassured.response.Response> createAccount(
        String path,
        String password,
        String confirmation
    ) {
        return given()
            .redirects()
            .follow(false)
            .formParam("password", password)
            .formParam("confirmation", confirmation)
            .post(path)
            .then()
            .extract();
    }

    private RequestSpecification admin() {
        return TestSessions.admin();
    }

    private Volunteer createVolunteer(String email, String username) {
        var volunteer = volunteerService.save(
            null,
            new VolunteerForm(
                "Test",
                email.substring(0, email.indexOf('@')),
                email,
                Volunteer.Diet.NONE,
                null,
                null,
                username,
                username == null ? null : PASSWORD,
                WorkshopType.ROBOTICS
            )
        );
        createdVolunteerIds.add(volunteer.getId());
        return volunteer;
    }
}
