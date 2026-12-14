// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.montrealjug.billetterie.ui.RegistrationController.ParticipantSubmission;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;

// a child is registered in the ages of its workshop (set on the workshop, else the ones of its type), in one workshop
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WorkshopAgesTest {

    static final String SIGNATURE = "signature-ages-test";

    @LocalServerPort
    int port;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

    @Autowired
    ActivityParticipantRepository activityParticipantRepository;

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    org.montrealjug.billetterie.repository.DefaultWorkshopRepository defaultWorkshopRepository;

    @Autowired
    org.montrealjug.billetterie.service.DefaultWorkshopService defaultWorkshopService;

    final List<Long> createdActivityIds = new ArrayList<>();
    Event event;
    Booker booker;
    int year;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        event = new Event();
        event.setTitle("Ages test event");
        event.setDescription("Test");
        event.setDate(LocalDate.now().plusDays(20));
        event = eventRepository.save(event);
        year = event.getDate().getYear();
        booker = new Booker();
        booker.setFirstName("Parent");
        booker.setLastName("Ages");
        booker.setEmail("parent-ages@test.org");
        booker.setEmailSignature(SIGNATURE);
        booker = bookerRepository.save(booker);
    }

    @AfterEach
    void tearDown() {
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteById(event.getId());
        bookerRepository.deleteById(booker.getEmail());
    }

    @Test
    void the_ages_of_a_workshop_are_its_own_else_the_ones_of_its_type() {
        var robotics = activity("Atelier robotique mBot", LocalTime.of(10, 0), null, null);
        assertThat(robotics.getEffectiveWorkshopType()).contains(WorkshopType.ROBOTICS);
        assertThat(robotics.getEffectiveMinAge()).isEqualTo(8);
        assertThat(robotics.getEffectiveMaxAge()).isEqualTo(10);
        // the year of birth only: 8 in the year of the event, or 11 (still 10 on the day if born late in the year)
        assertThat(robotics.acceptsBornIn(year - 8)).isTrue();
        assertThat(robotics.acceptsBornIn(year - 11)).isTrue();
        assertThat(robotics.acceptsBornIn(year - 7)).isFalse();
        assertThat(robotics.acceptsBornIn(year - 12)).isFalse();

        var custom = activity("Atelier robotique mBot (grands)", LocalTime.of(14, 0), 11, 13);
        assertThat(custom.acceptsBornIn(year - 8)).isFalse();
        assertThat(custom.acceptsBornIn(year - 12)).isTrue();

        var anyAge = activity("Atelier libre", LocalTime.of(14, 0), null, null);
        assertThat(anyAge.acceptsBornIn(year - 2)).isTrue();
        assertThat(anyAge.acceptsBornIn(year - 17)).isTrue();
    }

    @Test
    void a_child_out_of_the_ages_is_refused_with_its_age_in_the_language_of_the_page() {
        var robotics = activity("Atelier robotique mBot", LocalTime.of(10, 0), 8, 10);

        register(new ParticipantSubmission("Léo", "Ages", year - 18, robotics.getId(), SIGNATURE))
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body(
                "message",
                equalTo(
                    "Léo aura 18 ans en %d : « Atelier robotique mBot » est pour les enfants de 8 à 10 ans.".formatted(
                        year
                    )
                )
            );
        given()
            .cookie("lang", "en")
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Léo", "Ages", year - 5, robotics.getId(), SIGNATURE)))
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body(
                "message",
                equalTo("Léo will be 5 in %d: “Atelier robotique mBot” is for children aged 8 to 10.".formatted(year))
            );
        assertThat(registrations()).isZero();

        register(new ParticipantSubmission("Léo", "Ages", year - 9, robotics.getId(), SIGNATURE)).statusCode(200);
        assertThat(registrations()).isEqualTo(1);
    }

    @Test
    void a_child_is_registered_in_one_workshop_per_event() {
        var morning = activity("Atelier robotique mBot", LocalTime.of(10, 0), null, null);
        var afternoon = activity("Atelier robotique mBot (après midi / PM)", LocalTime.of(14, 0), null, null);

        // both in the same submission: nothing saved
        given()
            .contentType(ContentType.JSON)
            .body(
                List.of(
                    new ParticipantSubmission("Mia", "Ages", year - 9, morning.getId(), SIGNATURE),
                    new ParticipantSubmission("Mia", "Ages", year - 9, afternoon.getId(), SIGNATURE)
                )
            )
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body(
                "message",
                equalTo(
                    "Un enfant ne peut être inscrit qu'à un seul atelier par événement : Mia est déjà inscrit(e) à « Atelier robotique mBot »."
                )
            );
        assertThat(registrations()).isZero();

        // one, then the other later
        register(new ParticipantSubmission("Mia", "Ages", year - 9, morning.getId(), SIGNATURE)).statusCode(200);
        register(new ParticipantSubmission("Mia", "Ages", year - 9, afternoon.getId(), SIGNATURE)).statusCode(
            HttpStatus.BAD_REQUEST.value()
        );
        // the same workshop again: a no-op; a brother: fine
        register(new ParticipantSubmission("Mia", "Ages", year - 9, morning.getId(), SIGNATURE)).statusCode(200);
        register(new ParticipantSubmission("Noé", "Ages", year - 9, afternoon.getId(), SIGNATURE)).statusCode(200);
        assertThat(registrations()).isEqualTo(2);
    }

    @Test
    void the_admins_set_the_ages_of_a_workshop_in_its_form() {
        var robotics = activity("Atelier robotique mBot", LocalTime.of(10, 0), null, null);
        var form = given()
            .spec(TestSessions.admin())
            .get("/admin/events/" + event.getId() + "/activities/" + robotics.getId())
            .then()
            .statusCode(200)
            .extract()
            .asString();
        assertThat(form).contains("name=\"minAge\"", "name=\"maxAge\"");

        save(robotics, "9", "11").statusCode(302);
        var saved = activityRepository.findById(robotics.getId()).orElseThrow();
        assertThat(saved.getMinAge()).isEqualTo(9);
        assertThat(saved.getMaxAge()).isEqualTo(11);

        // the youngest first
        save(robotics, "12", "9").statusCode(400);
        // empty: the ages of the type again
        save(robotics, "", "").statusCode(302);
        assertThat(activityRepository.findById(robotics.getId()).orElseThrow().getEffectiveMinAge()).isEqualTo(8);
    }

    @Test
    void the_default_workshops_have_their_ages_too_and_give_them_to_the_new_events() {
        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("titleFr", "Atelier ages par défaut")
            .formParam("descriptionFr", "Texte")
            .formParam("time", "10:00")
            .formParam("maxParticipants", "12")
            .formParam("maxWaitingQueue", "4")
            .formParam("minAge", "6")
            .formParam("maxAge", "9")
            .post("/admin/defaults")
            .then()
            .statusCode(302);
        var workshop = defaultWorkshopRepository
            .findAllByOrderByStartTimeAscTitleFrAsc()
            .stream()
            .filter(w -> w.getTitleFr().equals("Atelier ages par défaut"))
            .findFirst()
            .orElseThrow();
        try {
            assertThat(workshop.getMinAge()).isEqualTo(6);
            assertThat(workshop.getMaxAge()).isEqualTo(9);
            assertThat(
                given()
                    .spec(TestSessions.admin())
                    .get("/admin/defaults/" + workshop.getId())
                    .then()
                    .statusCode(200)
                    .extract()
                    .asString()
            ).contains("name=\"minAge\"", "value=\"6\"", "value=\"9\"");

            defaultWorkshopService.addTo(event);
            var created = activityRepository.findAll().iterator();
            Activity copy = null;
            while (created.hasNext()) {
                var activity = created.next();
                if (activity.getEvent().getId() == event.getId()) {
                    createdActivityIds.add(activity.getId());
                    if (activity.getTitle().equals("Atelier ages par défaut")) {
                        copy = activity;
                    }
                }
            }
            assertThat(copy).isNotNull();
            assertThat(copy.getMinAge()).isEqualTo(6);
            assertThat(copy.getMaxAge()).isEqualTo(9);
        } finally {
            defaultWorkshopRepository.deleteById(workshop.getId());
        }
    }

    private io.restassured.response.ValidatableResponse save(Activity activity, String minAge, String maxAge) {
        return given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("title", activity.getTitle())
            .formParam("description", "Test")
            .formParam("time", "10:00")
            .formParam("maxParticipants", "12")
            .formParam("maxWaitingQueue", "4")
            .formParam("minAge", minAge)
            .formParam("maxAge", maxAge)
            .post("/admin/events/" + event.getId() + "/activities/" + activity.getId())
            .then();
    }

    private io.restassured.response.ValidatableResponse register(ParticipantSubmission submission) {
        return given()
            .contentType(ContentType.JSON)
            .body(List.of(submission))
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then();
    }

    private int registrations() {
        return activityParticipantRepository
            .findAllActivityParticipantByEventIdAndBookerEmail(event.getId(), booker.getEmail())
            .size();
    }

    private Activity activity(String title, LocalTime time, Integer minAge, Integer maxAge) {
        var activity = new Activity();
        activity.setTitle(title);
        activity.setDescription("Test");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.of(event.getDate(), time));
        activity.setMaxParticipants(12);
        activity.setMaxWaitingQueue(4);
        activity.setMinAge(minAge);
        activity.setMaxAge(maxAge);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        return activity;
    }
}
