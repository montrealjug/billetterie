// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailModel.VolunteerMessageEmail;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Participant;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerRole;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ParticipantRepository;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.montrealjug.billetterie.service.ParticipantNoteService;
import org.montrealjug.billetterie.service.VolunteerForm;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// the volunteer space (sign in, comments, alerts, feedback) and the admin tools around it
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VolunteerSpaceTest {

    static final String SESSION_COOKIE = "BILLETTERIE_SESSION";
    static final String PASSWORD = "volunteer-password";

    @LocalServerPort
    int port;

    @Autowired
    VolunteerService volunteerService;

    @Autowired
    ParticipantNoteService participantNoteService;

    @Autowired
    VolunteerRepository volunteerRepository;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    ParticipantRepository participantRepository;

    @MockitoSpyBean
    EmailService emailService;

    @Autowired
    PlatformTransactionManager transactionManager;

    final List<Long> createdEventIds = new ArrayList<>();
    final List<Long> createdActivityIds = new ArrayList<>();
    final List<String> createdBookerEmails = new ArrayList<>();
    final List<Long> createdVolunteerIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @AfterEach
    void tearDown() {
        // notes and participations go with their volunteer / event / child (on delete cascade)
        volunteerRepository.deleteAllById(createdVolunteerIds);
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteAllById(createdEventIds);
        bookerRepository.deleteAllById(createdBookerEmails);
    }

    @Test
    void a_volunteer_signs_in_to_their_space_only() {
        var volunteer = createVolunteer("space-volunteer", "space-volunteer@test.org");
        var session = signIn(volunteer.getUsername(), PASSWORD);

        given().spec(session).get("/admin/volunteer-space").then().statusCode(200);
        // the admin pages send them back to their space
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/events")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space"));
        // a wrong password does not open a session
        assertThat(TestSessions.postLogin(volunteer.getUsername(), "wrong-password").header("Location")).doesNotContain(
            "volunteer-space"
        );
    }

    @Test
    void a_volunteer_reports_a_child_and_the_admins_see_and_handle_the_alert() {
        var event = activeEvent();
        var booker = createBooker("reported-parent@test.org");
        var child = register(booker, createActivity(event, 12));
        var volunteer = createVolunteer(
            "reporting-volunteer",
            "reporting-volunteer@test.org",
            VolunteerRole.WORKSHOP_LEAD
        );
        var session = signIn(volunteer.getUsername(), PASSWORD);

        var note = given()
            .spec(session)
            .contentType(ContentType.JSON)
            .body(Map.of("participantId", child.getId(), "text", "Needs help with the stairs", "alert", true))
            .post("/admin/volunteer-space/notes")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath();
        given()
            .spec(session)
            .contentType(ContentType.JSON)
            .body(Map.of("participantId", child.getId(), "text", "Very good at Scratch", "alert", false))
            .post("/admin/volunteer-space/notes")
            .then()
            .statusCode(201);

        assertThat(note.getString("author")).isEqualTo(volunteer.getFullName());
        assertThat(participantNoteService.openAlertsByBooker()).containsEntry(booker.getEmail(), 1L);
        var notes = given()
            .spec(adminSession())
            .get("/admin/participants/" + child.getId() + "/notes")
            .then()
            .statusCode(200)
            .extract()
            .jsonPath();
        assertThat(notes.getList("text")).containsExactlyInAnyOrder(
            "Needs help with the stairs",
            "Very good at Scratch"
        );
        // the volunteers can't read the notes: admin only
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/participants/" + child.getId() + "/notes")
            .then()
            .statusCode(302);

        given()
            .spec(adminSession())
            .post("/admin/notes/" + note.getLong("id") + "/resolve")
            .then()
            .statusCode(200);
        assertThat(participantNoteService.openAlertsByBooker()).doesNotContainKey(booker.getEmail());
    }

    @Test
    void the_volunteers_never_get_the_emails_of_the_parents() {
        var event = activeEvent();
        var booker = createBooker("private-parent@test.org");
        register(booker, createActivity(event, 12));
        var volunteer = createVolunteer("discreet-volunteer", "discreet-volunteer@test.org");

        var page = given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .get("/admin/volunteer-space")
            .then()
            .statusCode(200)
            .extract()
            .asString();

        assertThat(page).contains("Parent Test").doesNotContain("private-parent@test.org");
        // the admins search the parents by email
        assertThat(given().spec(adminSession()).get("/admin/events").then().extract().asString()).contains(
            "private-parent@test.org"
        );
    }

    @Test
    void the_public_volunteer_link_refuses_bad_input_with_a_bad_request() {
        activeEvent();
        var volunteer = createVolunteer("careless-volunteer", "careless-volunteer@test.org");
        var link = "/volunteers/" + volunteer.getEmailSignature();

        // a meal option that does not exist (or of another event)
        given()
            .redirects()
            .follow(false)
            .formParam("mealOptionId", Long.MAX_VALUE)
            .post(link + "/meal")
            .then()
            .statusCode(400);
        given()
            .redirects()
            .follow(false)
            .formParam("dietNotes", "x".repeat(300))
            .post(link + "/diet")
            .then()
            .statusCode(400);
        assertThat(volunteerRepository.findById(volunteer.getId()).orElseThrow().getDietNotes()).isNull();
    }

    @Test
    void a_signed_in_volunteer_chooses_their_workshop_on_their_participation_page() {
        var event = activeEvent();
        var lego = createActivity(event, 12);
        lego.setWorkshopType(WorkshopType.LEGO_SPIKE);
        activityRepository.save(lego);
        var volunteer = createVolunteer("choosing-volunteer", "choosing-volunteer@test.org");
        var link = "/volunteers/" + volunteer.getEmailSignature();

        // « Ma participation » of the volunteer space: their personal page
        given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .redirects()
            .follow(false)
            .get("/admin/volunteer-space/participation")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith(link));

        // the morning only, then the workshop
        given()
            .redirects()
            .follow(false)
            .formParam("attending", true)
            .formParam("morning", true)
            .post(link + "/participation")
            .then()
            .statusCode(302);
        assertThat(given().get(link).then().statusCode(200).extract().asString())
            .contains("data-workshop-choice")
            .contains("value=\"LEGO_SPIKE\"");
        given()
            .redirects()
            .follow(false)
            .formParam("workshopType", "LEGO_SPIKE")
            .post(link + "/workshop")
            .then()
            .statusCode(302);
        var participation = volunteerService.findParticipation(volunteer, event).orElseThrow();
        assertThat(participation.getWorkshopType()).isEqualTo(WorkshopType.LEGO_SPIKE);
        assertThat(participation.isComingFor(true)).isTrue();
        assertThat(participation.isComingFor(false)).isFalse();

        // wherever the team needs them
        given()
            .redirects()
            .follow(false)
            .formParam("workshopType", "")
            .post(link + "/workshop")
            .then()
            .statusCode(302);
        assertThat(volunteerService.findParticipation(volunteer, event).orElseThrow().getWorkshopType()).isNull();

        // a workshop that is not in the event
        var types = volunteerService
            .workshopChoices(event)
            .stream()
            .map(VolunteerService.WorkshopChoice::type)
            .toList();
        java.util.Arrays.stream(WorkshopType.values())
            .filter(type -> !types.contains(type))
            .findFirst()
            .ifPresent(missing ->
                given()
                    .redirects()
                    .follow(false)
                    .formParam("workshopType", missing.name())
                    .post(link + "/workshop")
                    .then()
                    .statusCode(400)
            );
    }

    @Test
    void a_note_about_a_child_not_registered_to_the_event_is_refused() {
        activeEvent();
        var volunteer = createVolunteer("careful-volunteer", "careful-volunteer@test.org", VolunteerRole.WORKSHOP_LEAD);

        given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .contentType(ContentType.JSON)
            .body(Map.of("participantId", Long.MAX_VALUE, "text", "Who?", "alert", true))
            .post("/admin/volunteer-space/notes")
            .then()
            .statusCode(404);
    }

    @Test
    void an_empty_note_is_refused_with_a_message_not_a_server_error() {
        var event = activeEvent();
        var child = register(createBooker("empty-note-parent@test.org"), createActivity(event, 12));
        var volunteer = createVolunteer(
            "empty-note-volunteer",
            "empty-note-volunteer@test.org",
            VolunteerRole.WORKSHOP_LEAD
        );

        given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .contentType(ContentType.JSON)
            .body(Map.of("participantId", child.getId(), "text", "   ", "alert", false))
            .post("/admin/volunteer-space/notes")
            .then()
            .statusCode(400)
            .body("message", org.hamcrest.Matchers.equalTo("The comment is empty"));
    }

    @Test
    void an_invalid_feedback_goes_back_to_the_form() {
        var event = createEvent();
        var volunteer = createVolunteer("invalid-feedback-volunteer", "invalid-feedback-volunteer@test.org");
        volunteerService.answer(volunteer, event, true);

        given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .redirects()
            .follow(false)
            .formParam("rating", 6)
            .post("/admin/volunteer-space/feedback/" + event.getId())
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space/feedback/" + event.getId()));
        assertThat(volunteerService.findParticipation(volunteer, event).orElseThrow().hasFeedback()).isFalse();
    }

    @Test
    void the_feedback_is_only_asked_to_the_volunteers_who_can_sign_in() {
        var event = createEvent();
        var canSignIn = createVolunteer("signing-volunteer", "signing-volunteer@test.org");
        var linkOnly = volunteerService.save(null, VolunteerForm.of("Link", "Only", "link-only-volunteer@test.org"));
        createdVolunteerIds.add(linkOnly.getId());
        volunteerService.answer(canSignIn, event, true);
        volunteerService.answer(linkOnly, event, true);

        assertThat(volunteerService.feedbackRecipients(event)).containsExactly(canSignIn);
        assertThat(volunteerService.feedbackRecipientCounts(List.of(event))).containsEntry(event.getId(), 1L);
    }

    @Test
    void an_account_that_is_neither_admin_nor_volunteer_is_not_sent_in_a_redirect_loop() {
        var response = TestSessions.postLogin("actuator", "actuator");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).endsWith(":" + port + "/");
    }

    @Test
    void a_negative_minimum_of_volunteers_is_a_bad_request() {
        var event = createEvent();

        given()
            .spec(adminSession())
            .contentType(ContentType.URLENC)
            .formParam("title", "Workshop")
            .formParam("description", "Description")
            .formParam("time", "10:00")
            .formParam("maxParticipants", 12)
            .formParam("maxWaitingQueue", 4)
            .formParam("minVolunteers", -1)
            .redirects()
            .follow(false)
            .post("/admin/events/" + event.getId() + "/activities")
            .then()
            .statusCode(400);
    }

    @Test
    void a_blacklisted_booker_gets_no_booking_link() {
        var booker = createBooker("no-link-parent@test.org");
        booker.setBlacklisted(true);
        bookerRepository.save(booker);

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", booker.getEmail()))
            .post("/check-returning-booker")
            .then()
            .statusCode(204);

        verify(emailService, org.mockito.Mockito.after(500).never()).sendEmail(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void a_volunteer_gives_their_feedback_on_an_event() {
        var event = activeEvent();
        var volunteer = createVolunteer("feedback-volunteer", "feedback-volunteer@test.org");
        volunteerService.answer(volunteer, event, true);
        var session = signIn(volunteer.getUsername(), PASSWORD);

        given()
            .spec(session)
            .redirects()
            .follow(false)
            .formParam("rating", 4)
            .formParam("comment", "Great kids")
            .post("/admin/volunteer-space/feedback/" + event.getId())
            .then()
            .statusCode(302);

        var participation = volunteerService.findParticipation(volunteer, event).orElseThrow();
        assertThat(participation.getFeedbackRating()).isEqualTo(4);
        assertThat(participation.getFeedbackComment()).isEqualTo("Great kids");
        assertThat(
            given()
                .spec(adminSession())
                .get("/admin/events/" + event.getId() + "/volunteers")
                .then()
                .statusCode(200)
                .extract()
                .asString()
        ).contains("Great kids");
    }

    @Test
    void the_feedback_email_links_the_coming_volunteers_to_the_feedback_form() {
        // its own event: only this volunteer is asked (the shared database may have other volunteers)
        var event = createEvent();
        var volunteer = createVolunteer("asked-volunteer", "asked-volunteer@test.org");
        volunteerService.answer(volunteer, event, true);

        var count = given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("subject", "Feedback", "body", "How was it?"))
            .post("/admin/events/" + event.getId() + "/send-volunteer-feedback")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getInt("count");

        assertThat(count).isEqualTo(1);
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(2000).times(count)).sendEmail(captor.capture());
        assertThat(captor.getAllValues())
            .filteredOn(email -> email.to().getAddress().equals(volunteer.getEmail()))
            .singleElement()
            .satisfies(email -> {
                assertThat(email.type()).isEqualTo(EmailType.VOLUNTEER_FEEDBACK);
                assertThat(((VolunteerMessageEmail) email).personalLink()).endsWith(
                    "/admin/volunteer-space/feedback/" + event.getId()
                );
            });
    }

    @Test
    void the_workshops_page_shows_whether_each_workshop_has_its_minimum_of_volunteers() {
        var event = createEvent();
        var robotics = new Activity();
        robotics.setTitle("Atelier robotique avec les mBots");
        robotics.setStartTime(event.getDate().atTime(10, 0));
        var staffing = EventVolunteersController.staffing(robotics, List.of());
        assertThat(staffing.minimum()).isEqualTo(3);
        assertThat(staffing.missing()).isEqualTo(3);
        assertThat(staffing.isStaffed()).isFalse();

        given()
            .spec(adminSession())
            .get("/admin/events/" + event.getId() + "/volunteers")
            .then()
            .statusCode(200);
    }

    @Test
    void a_blacklisted_booker_can_not_register_children() {
        var event = createEvent();
        var activity = createActivity(event, 12);
        var booker = createBooker("blacklisted-parent@test.org");
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("blacklisted", true))
            .put("/admin/bookers/" + booker.getEmail() + "/blacklist")
            .then()
            .statusCode(200);

        given()
            .contentType(ContentType.JSON)
            .body(
                Map.of(
                    "firstName",
                    "Child",
                    "lastName",
                    "Test",
                    "yearOfBirth",
                    2018,
                    "activityId",
                    activity.getId(),
                    "bookerEmailSignature",
                    booker.getEmailSignature()
                )
            )
            .post("/events/" + event.getId() + "/registerParticipant")
            .then()
            .statusCode(403);
        assertThat(bookerRepository.findById(booker.getEmail()).orElseThrow().isBlacklisted()).isTrue();
        assertThat(
            given().spec(adminSession()).get("/admin/bookers?blacklistedOnly=true").then().extract().asString()
        ).contains(booker.getEmail());
    }

    @Test
    void a_csv_import_adds_the_new_volunteers_once() {
        var csv = "Nom et prénom\nImport Alice\nImport Bob;bob.import@test.org\n";

        importCsv(csv);
        importCsv(csv);

        var imported = volunteerRepository
            .findAllByOrderByLastNameAscFirstNameAsc()
            .stream()
            .filter(volunteer -> "Import".equals(volunteer.getLastName()))
            .toList();
        imported.forEach(volunteer -> createdVolunteerIds.add(volunteer.getId()));
        assertThat(imported).extracting(Volunteer::getFirstName).containsExactlyInAnyOrder("Alice", "Bob");
        assertThat(imported)
            .filteredOn(v -> "Alice".equals(v.getFirstName()))
            .singleElement()
            .satisfies(alice -> {
                assertThat(alice.hasEmail()).isFalse();
                assertThat(alice.getEmailSignature()).isNull();
            });
    }

    @Test
    void a_volunteer_needs_a_password_and_a_free_username_to_sign_in() {
        var volunteer = createVolunteer("unique-volunteer", "unique-volunteer@test.org");

        assertThat(
            given()
                .spec(adminSession())
                .contentType(ContentType.URLENC.withCharset("UTF-8"))
                .formParam("firstName", "Other")
                .formParam("lastName", "Volunteer")
                .formParam("username", "UNIQUE-volunteer")
                .formParam("password", PASSWORD)
                .post("/admin/volunteers")
                .then()
                .statusCode(200)
                .extract()
                .asString()
        ).contains("A volunteer already uses this username");
        assertThat(
            given()
                .spec(adminSession())
                .contentType(ContentType.URLENC.withCharset("UTF-8"))
                .formParam("firstName", "Other")
                .formParam("lastName", "Volunteer")
                .formParam("username", "admin")
                .formParam("password", PASSWORD)
                .post("/admin/volunteers")
                .then()
                .statusCode(200)
                .extract()
                .asString()
        ).contains("This username is reserved");
        // the password is never stored in clear
        assertThat(volunteerRepository.findById(volunteer.getId()).orElseThrow().getPasswordHash()).doesNotContain(
            PASSWORD
        );
    }

    @Test
    void only_the_volunteers_of_the_event_give_a_feedback() {
        var event = createEvent();
        var volunteer = createVolunteer("absent-volunteer", "absent-volunteer@test.org");
        var session = signIn(volunteer.getUsername(), PASSWORD);

        given()
            .spec(session)
            .get("/admin/volunteer-space/feedback/" + event.getId())
            .then()
            .statusCode(403);
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .formParam("rating", 1)
            .post("/admin/volunteer-space/feedback/" + event.getId())
            .then()
            .statusCode(403);
        assertThat(volunteerService.findParticipation(volunteer, event)).isEmpty();
    }

    @Test
    void only_a_check_in_volunteer_checks_the_children_of_the_event_of_the_day_in_and_out() {
        var event = activeEvent();
        var activity = createActivity(event, 12);
        var child = register(createBooker("moderated-parent@test.org"), activity);
        var otherActivity = createActivity(createEvent(), 12);
        var otherChild = register(createBooker("other-event-parent@test.org"), otherActivity);
        var volunteer = createVolunteer("future-checkin", "future-checkin@test.org");
        var session = signIn(volunteer.getUsername(), PASSWORD);

        // a volunteer: the parents' feedback, but no check-in box nor workshops, and the check-in is refused
        assertThat(given().spec(session).get("/admin/volunteer-space").then().statusCode(200).extract().asString())
            .contains("⭐ Parents' feedback")
            .doesNotContain("data-child-name=", "/admin/volunteer-space/workshops", "data-note-participant=\"");
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .contentType(ContentType.JSON)
            .body(Map.of("activityId", activity.getId(), "participantId", child.getId(), "checked", true))
            .put("/admin/volunteer-space/checkin")
            .then()
            .statusCode(org.hamcrest.Matchers.not(200));
        assertThat(checkInTime(activity, child)).isNull();

        // made Check-in by an admin: their session ends, the new right comes with the next sign in
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("role", "CHECKIN"))
            .put("/admin/volunteers/" + volunteer.getId() + "/role")
            .then()
            .statusCode(200);
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/volunteer-space")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/login"));
        var checkinSession = signIn(volunteer.getUsername(), PASSWORD);
        assertThat(given().spec(checkinSession).get("/admin/volunteer-space").then().extract().asString()).contains(
            "data-child-name=",
            // the strings of the page's script are escaped by JTE (`\/`, `\-`): the same address for the browser
            "\\/admin\\/volunteer\\-space\\/checkin",
            "undo-checkin-dialog"
        );
        for (var checked : List.of(true, false, true)) {
            given()
                .spec(checkinSession)
                .contentType(ContentType.JSON)
                .body(Map.of("activityId", activity.getId(), "participantId", child.getId(), "checked", checked))
                .put("/admin/volunteer-space/checkin")
                .then()
                .statusCode(200);
            assertThat(checkInTime(activity, child) != null).isEqualTo(checked);
        }
        // only the event of the day, the one of their space
        given()
            .spec(checkinSession)
            .contentType(ContentType.JSON)
            .body(Map.of("activityId", otherActivity.getId(), "participantId", otherChild.getId(), "checked", true))
            .put("/admin/volunteer-space/checkin")
            .then()
            .statusCode(404);
        assertThat(checkInTime(otherActivity, otherChild)).isNull();
        // still no admin page (the page of a QR code is theirs: see the test of the QR code)
        given()
            .spec(checkinSession)
            .redirects()
            .follow(false)
            .get("/admin/bookers")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space"));

        // back to a plain volunteer: the right stops at once
        volunteerService.setRole(volunteer.getId(), VolunteerRole.VOLUNTEER);
        given()
            .spec(checkinSession)
            .redirects()
            .follow(false)
            .get("/admin/volunteer-space")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/login"));
        assertThat(checkInTime(activity, child)).isNotNull();
    }

    @Test
    void the_workshop_leads_read_the_workshops_of_the_event_of_the_day_without_changing_them() {
        activeEvent();
        // a plain volunteer: not the workshops
        var plain = createVolunteer("workshops-plain", "workshops-plain@test.org");
        given()
            .spec(signIn(plain.getUsername(), PASSWORD))
            .redirects()
            .follow(false)
            .get("/admin/volunteer-space/workshops")
            .then()
            .statusCode(org.hamcrest.Matchers.not(200));
        var volunteer = createVolunteer("workshops-reader", "workshops-reader@test.org", VolunteerRole.WORKSHOP_LEAD);
        var page = given()
            .spec(signIn(volunteer.getUsername(), PASSWORD))
            .get("/admin/volunteer-space/workshops")
            .then()
            .statusCode(200)
            .extract()
            .asString();
        assertThat(page)
            .contains("Back to the event of the day", "Feedback")
            .doesNotContain("data-event-workshop", "Back to events");
    }

    @Test
    void an_organizer_manages_the_events_without_deleting_nor_the_rest_of_the_admin() {
        var event = activeEvent();
        var volunteer = createVolunteer("organizer-volunteer", "organizer-volunteer@test.org", VolunteerRole.ORGANIZER);
        // signed in: the events board, not the volunteer space
        assertThat(TestSessions.postLogin(volunteer.getUsername(), PASSWORD).header("Location")).endsWith(
            "/admin/events"
        );
        var session = signIn(volunteer.getUsername(), PASSWORD);

        var board = given().spec(session).get("/admin/events").then().statusCode(200).extract().asString();
        // no delete button, no admin section in the menu
        assertThat(board).doesNotContain("deleteEvent(this", "href=\"/admin/bookers\"", "href=\"/admin/data\"");
        // the sendings of the Bookers and Volunteers pages are the admins': not on the active event of an organizer
        assertThat(board).doesNotContain("data-audience=\"NEVER_SEATED\"", "data-audience=\"VOLUNTEERS_ALL\"");
        given()
            .spec(session)
            .get("/admin/events/" + event.getId() + "/volunteers")
            .then()
            .statusCode(200);
        given().spec(session).get("/admin/defaults").then().statusCode(200);
        // deleting, and the other admin pages: refused (back to their space)
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .delete("/admin/events/" + event.getId())
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space"));
        assertThat(eventRepository.findById(event.getId())).isPresent();
        for (var adminPage : List.of("/admin/bookers", "/admin/volunteers", "/admin/email-templates", "/admin/data")) {
            given()
                .spec(session)
                .redirects()
                .follow(false)
                .get(adminPage)
                .then()
                .statusCode(302)
                .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space"));
        }
        // an organizer is also check-in and workshop lead
        given().spec(session).get("/admin/volunteer-space/workshops").then().statusCode(200);
    }

    @Test
    void a_check_in_volunteer_opens_the_page_of_a_qr_code_but_not_the_events_board() {
        var event = activeEvent();
        var activity = createActivity(event, 12);
        var booker = createBooker("qr-parent@test.org");
        var child = register(booker, activity);
        var volunteer = createVolunteer("qr-checkin", "qr-checkin@test.org", VolunteerRole.CHECKIN);
        var session = signIn(volunteer.getUsername(), PASSWORD);

        // the page the QR code of the family opens, and its check-in
        given()
            .spec(session)
            .get("/admin/bookings/" + booker.getEmailSignature())
            .then()
            .statusCode(200);
        given()
            .spec(session)
            .contentType(ContentType.JSON)
            .body(Map.of("activityId", activity.getId(), "participantId", child.getId(), "checked", true))
            .put("/admin/bookings/checkin")
            .then()
            .statusCode(200);
        assertThat(checkInTime(activity, child)).isNotNull();
        // not the events board, nor the comments of the workshop leads
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .get("/admin/events")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/volunteer-space"));
        given()
            .spec(session)
            .redirects()
            .follow(false)
            .contentType(ContentType.JSON)
            .body(Map.of("participantId", child.getId(), "text", "Hello", "alert", false))
            .post("/admin/volunteer-space/notes")
            .then()
            .statusCode(org.hamcrest.Matchers.not(201));
    }

    private Instant checkInTime(Activity activity, Participant child) {
        // the participants of an activity are read in a transaction (lazy collection)
        return new TransactionTemplate(transactionManager).execute(status ->
            activityRepository
                .findById(activity.getId())
                .orElseThrow()
                .getParticipants()
                .stream()
                .filter(ap -> ap.getParticipant().getId() == child.getId())
                .findFirst()
                .orElseThrow()
                .getCheckInTime()
        );
    }

    @Test
    void the_session_of_a_volunteer_ends_with_a_new_password_or_their_deletion() {
        var renewed = createVolunteer("renewed-volunteer", "renewed-volunteer@test.org");
        var renewedSession = signIn(renewed.getUsername(), PASSWORD);
        var deleted = createVolunteer("deleted-volunteer", "deleted-volunteer@test.org");
        var deletedSession = signIn(deleted.getUsername(), PASSWORD);
        var kept = createVolunteer("kept-volunteer", "kept-volunteer@test.org");
        var keptSession = signIn(kept.getUsername(), PASSWORD);

        volunteerService.save(
            renewed.getId(),
            new VolunteerForm(
                "Test",
                "renewed-volunteer",
                renewed.getEmail(),
                Volunteer.Diet.NONE,
                null,
                null,
                "renewed-volunteer",
                "an-other-secret",
                WorkshopType.ROBOTICS
            )
        );
        volunteerService.delete(deleted.getId());
        // an admin change that is not about the credentials (no new password given) keeps the session
        volunteerService.save(
            kept.getId(),
            new VolunteerForm(
                "Test",
                "kept-volunteer",
                kept.getEmail(),
                Volunteer.Diet.VEGETARIAN,
                null,
                null,
                "kept-volunteer",
                "",
                WorkshopType.LEGO_SPIKE
            )
        );

        for (var endedSession : List.of(renewedSession, deletedSession)) {
            given()
                .spec(endedSession)
                .redirects()
                .follow(false)
                .get("/admin/volunteer-space")
                .then()
                .statusCode(302)
                .header("Location", org.hamcrest.Matchers.endsWith("/admin/login"));
        }
        given().spec(keptSession).get("/admin/volunteer-space").then().statusCode(200);
    }

    @Test
    void the_changes_without_the_csrf_token_of_the_session_are_refused() {
        var event = activeEvent();
        var child = register(createBooker("csrf-parent@test.org"), createActivity(event, 12));
        var volunteer = createVolunteer("csrf-volunteer", "csrf-volunteer@test.org", VolunteerRole.WORKSHOP_LEAD);
        var session = TestSessions.postLogin(volunteer.getUsername(), PASSWORD).cookie(TestSessions.SESSION_COOKIE);

        // the session cookie alone (a request forged by another site), then a token of another session
        for (var token : List.of("", TestSessions.csrf(null).token())) {
            given()
                .cookie(SESSION_COOKIE, session)
                .header(TestSessions.CSRF_HEADER, token)
                .contentType(ContentType.JSON)
                .body(Map.of("participantId", child.getId(), "text", "Forged", "alert", true))
                .post("/admin/volunteer-space/notes")
                .then()
                .statusCode(403);
        }
        assertThat(participantNoteService.notesOfParticipant(child.getId())).isEmpty();
    }

    private void importCsv(String csv) {
        given()
            .spec(adminSession())
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("text", csv)
            .formParam("nameOrder", "LAST_NAME_FIRST")
            .redirects()
            .follow(false)
            .post("/admin/volunteers/import")
            .then()
            .statusCode(302);
    }

    private Volunteer createVolunteer(String username, String email, VolunteerRole role) {
        var volunteer = createVolunteer(username, email);
        return volunteerService.setRole(volunteer.getId(), role);
    }

    private Volunteer createVolunteer(String username, String email) {
        var volunteer = volunteerService.save(
            null,
            new VolunteerForm(
                "Test",
                username,
                email,
                Volunteer.Diet.NONE,
                null,
                null,
                username,
                PASSWORD,
                WorkshopType.ROBOTICS
            )
        );
        createdVolunteerIds.add(volunteer.getId());
        return volunteer;
    }

    private RequestSpecification signIn(String username, String password) {
        return TestSessions.signIn(username, password);
    }

    private RequestSpecification adminSession() {
        return TestSessions.admin();
    }

    private Event activeEvent() {
        return eventRepository.findByActiveIsTrue().orElseGet(() -> {
            var event = createEvent();
            event.setActive(true);
            return eventRepository.save(event);
        });
    }

    private Event createEvent() {
        var event = new Event();
        event.setTitle("Volunteer space test event");
        event.setDescription("Test Description");
        event.setDate(LocalDate.now().plusDays(15));
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());
        return event;
    }

    private Activity createActivity(Event event, int maxParticipants) {
        var activity = new Activity();
        activity.setTitle("Test Activity");
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.now().plusDays(15));
        activity.setMaxParticipants(maxParticipants);
        activity.setMaxWaitingQueue(12);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        return activity;
    }

    private Booker createBooker(String email) {
        var booker = new Booker();
        booker.setFirstName("Parent");
        booker.setLastName("Test");
        booker.setEmail(email);
        booker.setEmailSignature("signature-" + email);
        booker.setCreationTime(Instant.now());
        createdBookerEmails.add(email);
        return bookerRepository.save(booker);
    }

    private Participant register(Booker booker, Activity activity) {
        var participant = new Participant();
        participant.setFirstName("Child");
        participant.setLastName("Test");
        participant.setYearOfBirth(2018);
        participant.setBooker(booker);
        participant = participantRepository.save(participant);
        var activityParticipant = new ActivityParticipant();
        activityParticipant.setActivity(activity);
        activityParticipant.setParticipant(participant);
        activityParticipant.getActivityParticipantKey().setActivityId(activity.getId());
        activityParticipant.getActivityParticipantKey().setParticipantId(participant.getId());
        activity.getParticipants().add(activityParticipant);
        activityRepository.save(activity);
        return participant;
    }
}
