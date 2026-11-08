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
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ParticipantRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EventEmailsControllerTest {

    static final String SESSION_COOKIE = "BILLETTERIE_SESSION";

    @LocalServerPort
    int port;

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

    final List<Long> createdEventIds = new ArrayList<>();
    final List<Long> createdActivityIds = new ArrayList<>();
    final List<String> createdBookerEmails = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @AfterEach
    void tearDown() {
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteAllById(createdEventIds);
        bookerRepository.deleteAllById(createdBookerEmails);
    }

    @Test
    void contact_buttons_should_email_the_parents_of_the_participants_or_of_the_waiting_list() {
        var event = createEvent();
        // 1 seat: the first parent's child is seated, the second one's is waiting
        var activity = createActivity(event, 1);
        var seatedParent = createBooker("seated-parent@test.org");
        var waitingParent = createBooker("waiting-parent@test.org");
        register(seatedParent, activity);
        register(waitingParent, activity);

        assertThat(send(event, "PARTICIPANTS")).isEqualTo(1);
        assertThat(send(event, "WAITING_LIST")).isEqualTo(1);

        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(2000).times(2)).sendEmail(captor.capture());
        assertThat(captor.getAllValues())
            .extracting(email -> email.type() + " " + email.to().getAddress())
            .containsExactlyInAnyOrder(
                EmailType.BOOKER_PARTICIPANTS + " seated-parent@test.org",
                EmailType.BOOKER_WAITING_LIST + " waiting-parent@test.org"
            );
    }

    @Test
    void email_icon_should_send_a_free_message_to_one_parent() {
        var event = createEvent();
        var parent = createBooker("direct-parent@test.org");
        register(parent, createActivity(event, 12));

        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("bookerEmail", parent.getEmail(), "subject", "Question", "body", "Hello"))
            .post("/admin/events/" + event.getId() + "/email-booker")
            .then()
            .statusCode(201);

        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(2000)).sendEmail(captor.capture());
        var email = (BookerMessageEmail) captor.getValue();
        assertThat(email.type()).isEqualTo(EmailType.BOOKER_DIRECT);
        assertThat(email.subjectOverride()).contains("Question");
        // a direct message is only what the admin wrote
        assertThat(email.withRegistrationLink()).isFalse();
    }

    private int send(Event event, String audience) {
        return given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("audience", audience, "subject", "About {event}", "body", "Hi {firstName}"))
            .post("/admin/events/" + event.getId() + "/send-email")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getInt("count");
    }

    private Event createEvent() {
        var event = new Event();
        event.setTitle("Email test event");
        event.setDescription("Test Description");
        event.setDate(LocalDate.now().plusDays(20));
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());
        return event;
    }

    private Activity createActivity(Event event, int maxParticipants) {
        var activity = new Activity();
        activity.setTitle("Test Activity");
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.now().plusDays(20));
        activity.setMaxParticipants(maxParticipants);
        activity.setMaxWaitingQueue(12);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        event.getActivities().add(activity);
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

    private void register(Booker booker, Activity activity) {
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
    }

    private RequestSpecification adminSession() {
        return TestSessions.admin();
    }
}
