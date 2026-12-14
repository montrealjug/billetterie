// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.DefaultWorkshopRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// the default workshops (Events › Defaults) and the events created with them
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DefaultsTest {

    @LocalServerPort
    int port;

    @Autowired
    DefaultWorkshopRepository defaultWorkshopRepository;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    final List<Long> createdEventIds = new ArrayList<>();
    // the tests share the database of the app (Docker Compose): they only remove what they created
    final java.util.Set<Long> defaultsBefore = new java.util.HashSet<>();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        defaultWorkshopRepository.findAll().forEach(workshop -> defaultsBefore.add(workshop.getId()));
    }

    @AfterEach
    void tearDown() {
        defaultWorkshopRepository.findAll().forEach(workshop -> {
            if (!defaultsBefore.contains(workshop.getId())) {
                defaultWorkshopRepository.delete(workshop);
            }
        });
        eventRepository.deleteAllById(createdEventIds);
    }

    @Test
    void a_new_event_gets_the_default_workshops_in_french_and_english() {
        addDefault(
            "10:00",
            "Atelier robotique - 8 à 10 ans",
            "Robotics Workshop - Ages 8 to 10",
            "Des **robots**",
            "Some **robots**"
        )
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/defaults"));
        addDefault("14:00", "Atelier Lego (après midi / PM)", "", "Des briques", "").statusCode(302);
        assertThat(adminPage("/admin/defaults")).contains(
            "Atelier robotique - 8 à 10 ans",
            "Robotics Workshop - Ages 8 to 10"
        );
        assertThat(adminPage("/admin/events/createEvent")).contains("default workshops", "withDefaultWorkshops");

        var date = LocalDate.now().plusDays(40);
        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("title", "Defaults test event")
            .formParam("description", "Test")
            .formParam("date", date.toString())
            .formParam("withDefaultWorkshops", "true")
            .post("/admin/events")
            .then()
            .statusCode(302);
        var event = eventRepository
            .findAllByOrderByDateDescIdDesc()
            .stream()
            .filter(e -> e.getTitle().equals("Defaults test event"))
            .findFirst()
            .orElseThrow();
        createdEventIds.add(event.getId());

        var activities = activities(event)
            .stream()
            .filter(
                a ->
                    // the tests share the database of the app: its own default workshops are added too
                    a.getTitle().equals("Atelier robotique - 8 à 10 ans") ||
                    a.getTitle().equals("Atelier Lego (après midi / PM)")
            )
            .toList();
        assertThat(activities).hasSize(2);
        var robotics = activities.getFirst();
        // one column per language
        assertThat(robotics.getTitle()).isEqualTo("Atelier robotique - 8 à 10 ans");
        assertThat(robotics.getTitleEn()).isEqualTo("Robotics Workshop - Ages 8 to 10");
        assertThat(robotics.getDescription()).isEqualTo("Des **robots**");
        assertThat(robotics.getDescriptionEn()).isEqualTo("Some **robots**");
        assertThat(robotics.getStartTime()).isEqualTo(date.atTime(10, 0));
        // no English: the French text on the English pages too
        assertThat(activities.get(1).getTitle()).isEqualTo("Atelier Lego (après midi / PM)");
        assertThat(activities.get(1).title(true)).isEqualTo("Atelier Lego (après midi / PM)");
        assertThat(activities.get(1).description(true)).isEqualTo("Des briques");

        // the public pages: one part per language tab
        var description = Utils.activityDescriptionToHtml(robotics);
        assertThat(description).contains(
            "<div data-lang=\"fr\"><p>Des <strong>robots</strong></p>",
            "<div data-lang=\"en\"><p>Some <strong>robots</strong></p>"
        );
    }

    @Test
    void an_event_without_the_box_gets_no_workshop_and_a_wrong_default_is_refused() {
        addDefault("10:00", "Atelier", "", "Texte", "").statusCode(302);
        var count = defaultWorkshopRepository.count();
        // only https images
        var page = given()
            .spec(TestSessions.admin())
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("titleFr", "Atelier")
            .formParam("descriptionFr", "Texte")
            .formParam("time", "10:00")
            .formParam("maxParticipants", "12")
            .formParam("maxWaitingQueue", "4")
            .formParam("imageUrl", "http://example.com/image.png")
            .post("/admin/defaults")
            .then()
            .statusCode(200)
            .extract()
            .asString();
        assertThat(page).contains("The image address must start with https://", "value=\"Atelier\"");
        assertThat(defaultWorkshopRepository.count()).isEqualTo(count);

        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("title", "No defaults test event")
            .formParam("description", "Test")
            .formParam("date", LocalDate.now().plusDays(41).toString())
            .post("/admin/events")
            .then()
            .statusCode(302);
        var event = eventRepository
            .findAllByOrderByDateDescIdDesc()
            .stream()
            .filter(e -> e.getTitle().equals("No defaults test event"))
            .findFirst()
            .orElseThrow();
        createdEventIds.add(event.getId());
        assertThat(activities(event)).isEmpty();
    }

    @Test
    void the_workshops_of_an_event_become_defaults_split_in_french_and_english() {
        var event = new Event();
        event.setTitle("Copied test event");
        event.setDescription("Test");
        event.setDate(LocalDate.now().plusDays(42));
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());
        var activity = new Activity();
        activity.setEvent(event);
        activity.setTitle("Atelier jeux vidéo (après midi / PM)");
        activity.setTitleEn("Video Game Workshop");
        activity.setDescription("Créer un jeu.");
        activity.setDescriptionEn("Create a game.");
        activity.setStartTime(LocalDateTime.of(event.getDate(), java.time.LocalTime.of(14, 0)));
        activity.setMaxParticipants(10);
        activity.setMaxWaitingQueue(2);
        activityRepository.save(activity);

        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .post("/admin/defaults/copy-from/" + event.getId())
            .then()
            .statusCode(302);

        var copied = defaultWorkshopRepository
            .findAllByOrderByStartTimeAscTitleFrAsc()
            .stream()
            .filter(workshop -> workshop.getTitleFr().startsWith("Atelier jeux vidéo"))
            .findFirst()
            .orElseThrow();
        assertThat(copied.getTitleFr()).isEqualTo("Atelier jeux vidéo (après midi / PM)");
        assertThat(copied.getTitleEn()).isEqualTo("Video Game Workshop");
        // the French and English columns of the workshop
        assertThat(copied.getDescriptionFr()).isEqualTo("Créer un jeu.");
        assertThat(copied.getDescriptionEn()).isEqualTo("Create a game.");
        assertThat(copied.getMaxParticipants()).isEqualTo(10);

        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .post("/admin/defaults/" + copied.getId() + "/delete")
            .then()
            .statusCode(302);
        assertThat(defaultWorkshopRepository.findById(copied.getId())).isEmpty();
    }

    @Test
    void the_event_description_is_edited_in_french_and_english_tabs() {
        var event = new Event();
        event.setTitle("Tabs test event");
        event.setDescription("Bonjour **parents**");
        event.setDescriptionEn("Hello **parents**");
        event.setDate(LocalDate.now().plusDays(43));
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());

        // the French and English columns, one tab each
        assertThat(adminPage("/admin/events/" + event.getId())).contains(
            "Bonjour **parents**</textarea>",
            "Hello **parents**</textarea>"
        );
        given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("title", "Tabs test event")
            .formParam("descriptionFr", "Bonjour **les parents**")
            .formParam("descriptionEn", "Hello **parents**")
            .formParam("titleEn", "Tabs test event (EN)")
            .formParam("date", event.getDate().toString())
            .post("/admin/events/" + event.getId())
            .then()
            .statusCode(302);
        var saved = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(saved.getDescription()).isEqualTo("Bonjour **les parents**");
        assertThat(saved.getDescriptionEn()).isEqualTo("Hello **parents**");
        assertThat(saved.getTitleEn()).isEqualTo("Tabs test event (EN)");
        assertThat(saved.isTranslationToCheck()).isFalse();
    }

    @Test
    void the_defaults_are_for_the_admins_only() {
        given()
            .redirects()
            .follow(false)
            .get("/admin/defaults")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("/admin/login"));
    }

    private io.restassured.response.ValidatableResponse addDefault(
        String time,
        String titleFr,
        String titleEn,
        String descriptionFr,
        String descriptionEn
    ) {
        return given()
            .spec(TestSessions.admin())
            .redirects()
            .follow(false)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("titleFr", titleFr)
            .formParam("titleEn", titleEn)
            .formParam("descriptionFr", descriptionFr)
            .formParam("descriptionEn", descriptionEn)
            .formParam("time", time)
            .formParam("maxParticipants", "12")
            .formParam("maxWaitingQueue", "4")
            .formParam("imageUrl", "https://example.com/image.png")
            .post("/admin/defaults")
            .then();
    }

    private List<Activity> activities(Event event) {
        return new TransactionTemplate(transactionManager).execute(status ->
            java.util.stream.StreamSupport.stream(activityRepository.findAll().spliterator(), false)
                .filter(a -> a.getEvent().getId() == event.getId())
                .sorted(Comparator.comparing(Activity::getStartTime))
                .peek(a -> a.getEvent().getId())
                .toList()
        );
    }

    private String adminPage(String path) {
        return given().spec(TestSessions.admin()).get(path).then().statusCode(200).extract().asString();
    }
}
