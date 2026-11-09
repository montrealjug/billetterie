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
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ParticipantRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

// a few days before the event, the parents of the seated children confirm that they come
@SpringBootTest(webEnvironment = RANDOM_PORT)
class BookerAttendanceTest {

    @LocalServerPort
    int port;

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

    @Autowired
    ActivityParticipantRepository activityParticipantRepository;

    @Autowired
    ParticipantRepository participantRepository;

    @MockitoSpyBean
    EmailService emailService;

    final List<Long> createdActivityIds = new ArrayList<>();
    final List<String> createdBookerEmails = new ArrayList<>();

    Event event;
    Booker seated;
    Booker waiting;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        event = new Event();
        event.setTitle("Attendance test event");
        event.setDescription("Test Description");
        event.setDate(LocalDate.now().plusDays(3));
        event = eventRepository.save(event);
        // one seat: the second child waits
        var robots = createActivity();
        seated = createBooker("parent-seated@test.org");
        register(seated, robots, "Léa");
        waiting = createBooker("parent-waiting@test.org");
        register(waiting, robots, "Tom");
    }

    @AfterEach
    void tearDown() {
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteById(event.getId());
        bookerRepository.deleteAllById(createdBookerEmails);
    }

    @Test
    void the_parents_of_the_seated_children_confirm_and_the_admins_see_a_green_check() {
        var count = sendConfirmEmail();

        // the seated child only, not the waiting list
        assertThat(count).isEqualTo(1);
        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(5000)).sendEmail(captor.capture());
        var email = (BookerMessageEmail) captor.getValue();
        assertThat(email.type()).isEqualTo(EmailType.BOOKER_ATTENDANCE);
        assertThat(email.to().getAddress()).isEqualTo(seated.getEmail());
        var link = "/bookings/" + seated.getEmailSignature() + "/attendance/" + event.getId();
        assertThat(email.variables().get("link")).endsWith(link);

        // opening the link confirms nothing (mail scanners): the button does, grey until each seated child is checked
        var childId = activityParticipantRepository
            .findAllActivityParticipantByEventIdAndBookerEmail(event.getId(), seated.getEmail())
            .getFirst()
            .getParticipant()
            .getId();
        assertThat(given().get(link).then().statusCode(200).extract().asString()).contains(
            "Je confirme leur présence",
            "Léa",
            "name=\"children\" value=\"" + childId + "\"",
            "id=\"attendance-submit\" disabled"
        );
        assertThat(confirmed(seated)).isFalse();
        // without the child checked: refused
        given()
            .redirects()
            .follow(false)
            .post(link)
            .then()
            .statusCode(302)
            .header("Location", endsWith("?missing=true"));
        assertThat(confirmed(seated)).isFalse();
        given()
            .redirects()
            .follow(false)
            .formParam("children", childId)
            .post(link)
            .then()
            .statusCode(302)
            .header("Location", endsWith("?confirmed=true"));
        assertThat(confirmed(seated)).isTrue();
        assertThat(given().get(link).then().statusCode(200).extract().asString())
            .contains("Présence déjà confirmée")
            .doesNotContain("Je confirme leur présence");

        // the board: a green check next to the child; a new sending skips the confirmed parents
        assertThat(
            given().spec(TestSessions.admin()).get("/admin/events").then().statusCode(200).extract().asString()
        ).contains("data-presence-confirmed");
        assertThat(sendConfirmEmail()).isZero();
    }

    @Test
    void a_child_on_the_waiting_list_has_nothing_to_confirm() {
        var link = "/bookings/" + waiting.getEmailSignature() + "/attendance/" + event.getId();
        assertThat(given().get(link).then().statusCode(200).extract().asString())
            .contains("Waiting list: nothing to confirm")
            .doesNotContain("name=\"children\"", "id=\"attendance-submit\"");
        given().redirects().follow(false).post(link).then().statusCode(302);
        assertThat(
            activityParticipantRepository
                .findAllActivityParticipantByEventIdAndBookerEmail(event.getId(), waiting.getEmail())
                .getFirst()
                .getConfirmationTime()
        ).isNull();
    }

    @Test
    void a_parent_without_child_at_the_event_or_an_unknown_link_can_not_confirm() {
        var stranger = createBooker("parent-stranger@test.org");
        given()
            .get("/bookings/" + stranger.getEmailSignature() + "/attendance/" + event.getId())
            .then()
            .statusCode(403);
        given()
            .get("/bookings/unknown-signature/attendance/" + event.getId())
            .then()
            .statusCode(404);
        given()
            .post("/bookings/unknown-signature/attendance/" + event.getId())
            .then()
            .statusCode(404);
    }

    private int sendConfirmEmail() {
        return given()
            .spec(TestSessions.admin())
            .contentType(ContentType.JSON)
            .body(
                Map.of(
                    "audience",
                    "ATTENDANCE",
                    "subject",
                    "Confirmez {event}",
                    "body",
                    "Bonjour {firstName}\n[Je confirme]({link})"
                )
            )
            .post("/admin/events/" + event.getId() + "/send-email")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getInt("count");
    }

    private boolean confirmed(Booker booker) {
        return activityParticipantRepository
            .findAllActivityParticipantByEventIdAndBookerEmail(event.getId(), booker.getEmail())
            .stream()
            .allMatch(registration -> registration.getConfirmationTime() != null);
    }

    private Activity createActivity() {
        var activity = new Activity();
        activity.setTitle("Atelier robotique / Robotics Workshop");
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.of(event.getDate(), java.time.LocalTime.of(10, 0)));
        activity.setMaxParticipants(1);
        activity.setMaxWaitingQueue(12);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        return activity;
    }

    private Booker createBooker(String email) {
        var booker = new Booker();
        booker.setFirstName("Parent");
        booker.setLastName("Attendance");
        booker.setEmail(email);
        booker.setEmailSignature("signature-" + email);
        createdBookerEmails.add(email);
        return bookerRepository.save(booker);
    }

    private void register(Booker booker, Activity activity, String firstName) {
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
        activity.getParticipants().add(activityParticipant);
        activityRepository.save(activity);
    }
}
