// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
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
import org.montrealjug.billetterie.email.EmailModel.BookerMessageEmail;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Participant;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerFeedbackRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ParticipantRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

// the parents of the children who came (checked in) are asked for their feedback, and only they can answer
@SpringBootTest(webEnvironment = RANDOM_PORT)
class BookerFeedbackTest {

    @LocalServerPort
    int port;

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

    @Autowired
    ParticipantRepository participantRepository;

    @Autowired
    BookerFeedbackRepository bookerFeedbackRepository;

    @MockitoSpyBean
    EmailService emailService;

    final List<Long> createdEventIds = new ArrayList<>();
    final List<Long> createdActivityIds = new ArrayList<>();
    final List<String> createdBookerEmails = new ArrayList<>();

    Event event;
    Booker came;
    Booker didNotCome;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        event = new Event();
        event.setTitle("Feedback test event");
        event.setDescription("Test Description");
        event.setDate(LocalDate.now().minusDays(2));
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());
        var robots = createActivity("Robots");
        var games = createActivity("Video games");

        came = createBooker("parent-came@test.org", false);
        register(came, robots, "Léa", Instant.now());
        register(came, games, "Tom", Instant.now());
        didNotCome = createBooker("parent-absent@test.org", false);
        register(didNotCome, robots, "Zoé", null);
        var blacklisted = createBooker("parent-blacklisted@test.org", true);
        register(blacklisted, games, "Max", Instant.now());
    }

    @AfterEach
    void tearDown() {
        // the feedbacks go with their event (on delete cascade)
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteAllById(createdEventIds);
        bookerRepository.deleteAllById(createdBookerEmails);
    }

    @Test
    void only_the_parents_of_the_children_who_came_are_asked_but_never_the_blacklisted_ones() {
        var count = given()
            .spec(TestSessions.admin())
            .contentType(ContentType.JSON)
            .body(
                Map.of(
                    "audience",
                    "CHECKED_IN",
                    "subject",
                    "Avis sur {event}",
                    "body",
                    "Merci {firstName}\n[Avis]({link})"
                )
            )
            .post("/admin/events/" + event.getId() + "/send-email")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getInt("count");

        assertThat(count).isEqualTo(1);
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(5000)).sendEmail(captor.capture());
        var email = (BookerMessageEmail) captor.getValue();
        assertThat(email.type()).isEqualTo(EmailType.BOOKER_FEEDBACK);
        assertThat(email.to().getAddress()).isEqualTo(came.getEmail());
        // the button leads to the parent's own feedback form of this event
        assertThat(email.variables().get("link")).endsWith(
            "/bookings/" + came.getEmailSignature() + "/feedback/" + event.getId()
        );
        assertThat(email.subjectOverride()).contains("Avis sur Feedback test event");
    }

    @Test
    void a_parent_whose_children_came_rates_the_event_and_can_change_their_answer() {
        var form = form(came);
        assertThat(given().get(form).then().statusCode(200).extract().asString()).contains(
            "Léa",
            "Robots",
            "Tom",
            "Video games"
        );

        answer(form, "4", "Super atelier").then().statusCode(302).header("Location", endsWith("?saved=true"));
        answer(form, "5", "Encore mieux").then().statusCode(302).header("Location", endsWith("?saved=true"));
        // a wrong or missing rating changes nothing
        answer(form, "9", "trop").then().statusCode(302).header("Location", endsWith("?invalid=true"));
        answer(form, null, "sans note").then().statusCode(302).header("Location", endsWith("?invalid=true"));

        var feedback = bookerFeedbackRepository
            .findByBookerEmailAndEventId(came.getEmail(), event.getId())
            .orElseThrow();
        assertThat(feedback.getRating()).isEqualTo(5);
        assertThat(feedback.getComment()).isEqualTo("Encore mieux");
        assertThat(bookerFeedbackRepository.findByEventIdOrderByUpdateTimeDesc(event.getId())).hasSize(1);

        // the admins read it, with the children who came and their workshop
        assertThat(adminPage("/admin/events/" + event.getId() + "/feedback")).contains(
            "1 answer(s) from 1 parent(s)",
            "5.0/5",
            "Encore mieux",
            "Léa · Robots",
            "Tom · Video games"
        );
        assertThat(adminPage("/admin/events")).contains("1 answer(s) · average", "Encore mieux");
    }

    @Test
    void the_comment_of_a_parent_is_never_read_as_html() {
        answer(form(came), "3", "<script>alert(1)</script>").then().statusCode(302);

        assertThat(adminPage("/admin/events/" + event.getId() + "/feedback"))
            .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
            .doesNotContain("<script>alert(1)");
    }

    @Test
    void a_parent_whose_children_did_not_come_can_not_answer() {
        var form = form(didNotCome);
        assertThat(given().get(form).then().statusCode(403).extract().asString())
            .contains("réservé aux parents des enfants venus")
            .doesNotContain("name=\"rating\"");

        answer(form, "1", "spam").then().statusCode(302);

        assertThat(
            bookerFeedbackRepository.findByBookerEmailAndEventId(didNotCome.getEmail(), event.getId())
        ).isEmpty();
        given()
            .get("/bookings/unknown-signature/feedback/" + event.getId())
            .then()
            .statusCode(404);
        given()
            .get("/bookings/" + came.getEmailSignature() + "/feedback/999999999")
            .then()
            .statusCode(404);
    }

    @Test
    void the_answers_are_for_the_admins_only() {
        given()
            .redirects()
            .follow(false)
            .get("/admin/events/" + event.getId() + "/feedback")
            .then()
            .statusCode(302)
            .header("Location", endsWith("/admin/login"));
    }

    private String form(Booker booker) {
        return "/bookings/" + booker.getEmailSignature() + "/feedback/" + event.getId();
    }

    private String adminPage(String path) {
        return given().spec(TestSessions.admin()).get(path).then().statusCode(200).extract().asString();
    }

    private Response answer(String form, String rating, String comment) {
        var request = given().redirects().follow(false).contentType(ContentType.URLENC.withCharset("UTF-8"));
        if (rating != null) {
            request.formParam("rating", rating);
        }
        return request.formParam("comment", comment).post(form);
    }

    private Activity createActivity(String title) {
        var activity = new Activity();
        activity.setTitle(title);
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.now().minusDays(2));
        activity.setMaxParticipants(12);
        activity.setMaxWaitingQueue(12);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        return activity;
    }

    private Booker createBooker(String email, boolean isBlacklisted) {
        var booker = new Booker();
        booker.setFirstName("Parent");
        booker.setLastName("Feedback");
        booker.setEmail(email);
        booker.setEmailSignature("signature-" + email);
        booker.setBlacklisted(isBlacklisted);
        createdBookerEmails.add(email);
        return bookerRepository.save(booker);
    }

    private void register(Booker booker, Activity activity, String firstName, Instant checkInTime) {
        var participant = new Participant();
        participant.setFirstName(firstName);
        participant.setLastName("Child");
        participant.setYearOfBirth(2018);
        participant.setBooker(booker);
        participant = participantRepository.save(participant);
        var activityParticipant = new ActivityParticipant();
        activityParticipant.setActivity(activity);
        activityParticipant.setParticipant(participant);
        activityParticipant.getActivityParticipantKey().setActivityId(activity.getId());
        activityParticipant.getActivityParticipantKey().setParticipantId(participant.getId());
        activityParticipant.setCheckInTime(checkInTime);
        activity.getParticipants().add(activityParticipant);
        activityRepository.save(activity);
    }
}
