// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.MealOptionRepository;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.security.TestSessions;
import org.montrealjug.billetterie.service.VolunteerForm;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VolunteersControllerTest {

    static final String SESSION_COOKIE = "BILLETTERIE_SESSION";

    @LocalServerPort
    int port;

    @Autowired
    VolunteerRepository volunteerRepository;

    @Autowired
    VolunteerService volunteerService;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    EmailTemplateService emailTemplateService;

    @Autowired
    MealOptionRepository mealOptionRepository;

    @MockitoSpyBean
    EmailService emailService;

    final List<Long> createdEventIds = new ArrayList<>();
    final List<String> createdVolunteerEmails = new ArrayList<>();
    final List<Long> createdMealOptionIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @AfterEach
    void tearDown() {
        // participations, meal options and allergies go with their volunteer / event
        createdVolunteerEmails.forEach(email ->
            volunteerRepository.findByEmailIgnoreCase(email).ifPresent(volunteerRepository::delete)
        );
        mealOptionRepository.deleteAllById(createdMealOptionIds);
        eventRepository.deleteAllById(createdEventIds);
        emailTemplateService.reset(EmailType.VOLUNTEER_CHECKED_IN);
    }

    @Test
    void admin_should_create_a_volunteer_with_a_personal_link_and_reject_a_duplicated_email() {
        given()
            .spec(adminSession())
            .redirects()
            .follow(false)
            // like a browser: form encoded in UTF-8 (accents)
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("firstName", "Julie")
            .formParam("lastName", "Bénévole")
            .formParam("email", "Julie.Volunteer@Test.org")
            .formParam("diet", "VEGAN")
            .formParam("allergies", "PEANUTS", "SESAME")
            .post("/admin/volunteers")
            .then()
            .statusCode(302);
        createdVolunteerEmails.add("julie.volunteer@test.org");

        var volunteer = volunteerRepository.findByEmailIgnoreCase("julie.volunteer@test.org").orElseThrow();
        assertThat(volunteer.getEmail()).isEqualTo("julie.volunteer@test.org");
        assertThat(volunteer.getEmailSignature()).isNotBlank();
        assertThat(volunteer.getDiet()).isEqualTo(Volunteer.Diet.VEGAN);
        assertThat(volunteer.getAllergies()).containsExactlyInAnyOrder(
            Volunteer.Allergy.PEANUTS,
            Volunteer.Allergy.SESAME
        );
        assertThat(adminPage("/admin/volunteers")).contains("julie.volunteer@test.org");

        var duplicate = given()
            .spec(adminSession())
            .contentType(ContentType.URLENC.withCharset("UTF-8"))
            .formParam("firstName", "Other")
            .formParam("lastName", "Person")
            .formParam("email", "julie.volunteer@test.org")
            .post("/admin/volunteers")
            .then()
            .statusCode(200)
            .extract()
            .asString();
        assertThat(duplicate).contains("A volunteer already uses this email address");
    }

    @Test
    void the_volunteers_who_accepted_come_first_then_the_ones_without_answer_then_the_ones_who_declined() {
        var event = activeEvent();
        // alphabetically « Aaron » would be first: he said no, he comes last
        var declined = volunteerService.save(null, VolunteerForm.of("Aaron", "Aaa-Order", "order-declined@test.org"));
        createdVolunteerEmails.add("order-declined@test.org");
        volunteerService.answer(declined, event, false);
        volunteerService.save(null, VolunteerForm.of("Bob", "Bbb-Order", "order-no-answer@test.org"));
        createdVolunteerEmails.add("order-no-answer@test.org");
        var coming = volunteerService.save(null, VolunteerForm.of("Zoé", "Zzz-Order", "order-coming@test.org"));
        createdVolunteerEmails.add("order-coming@test.org");
        volunteerService.answer(coming, event, true);

        var page = adminPage("/admin/volunteers");
        assertThat(page.indexOf("order-coming@test.org")).isLessThan(page.indexOf("order-no-answer@test.org"));
        assertThat(page.indexOf("order-no-answer@test.org")).isLessThan(page.indexOf("order-declined@test.org"));
        assertThat(page).contains("No answer yet").contains("Not coming");
    }

    @Test
    void admin_should_check_in_a_volunteer_and_choose_their_meal() {
        var event = activeEvent();
        var volunteer = createVolunteer("checkin-volunteer@test.org");
        var pizza = volunteerService.addMealOption(event, "Pizza");
        createdMealOptionIds.add(pizza.getId());

        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("checked", true))
            .put("/admin/volunteers/" + volunteer.getId() + "/checkin")
            .then()
            .statusCode(200);
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("mealOptionId", pizza.getId()))
            .put("/admin/volunteers/" + volunteer.getId() + "/meal")
            .then()
            .statusCode(200);

        var participation = volunteerService.findParticipation(volunteer, event).orElseThrow();
        assertThat(participation.getCheckInTime()).isNotNull();
        // a checked-in volunteer is attending
        assertThat(participation.getAttending()).isTrue();
        assertThat(participation.getMealOption().getLabel()).isEqualTo("Pizza");
        assertThat(volunteerService.checkedInEventCounts()).containsEntry(volunteer.getId(), 1L);
        assertThat(adminPage("/admin/events/" + event.getId() + "/meals")).contains("Pizza", "Test Volunteer");
    }

    @Test
    void admin_should_move_a_volunteer_for_one_event_without_changing_their_default_workshop() {
        var event = activeEvent();
        var past = new Event();
        past.setTitle("Past test event");
        past.setDescription("Test Description");
        past.setDate(LocalDate.now().minusDays(60));
        past = eventRepository.save(past);
        createdEventIds.add(past.getId());
        var volunteer = createVolunteer("moved-volunteer@test.org");
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("workshopType", "ROBOTICS"))
            .put("/admin/volunteers/" + volunteer.getId() + "/default-workshop")
            .then()
            .statusCode(200);
        volunteerService.answer(volunteerRepository.findById(volunteer.getId()).orElseThrow(), past, true);
        volunteerService.answer(volunteerRepository.findById(volunteer.getId()).orElseThrow(), event, true);

        // moved for the active event only
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("workshopType", "LEGO_SPIKE"))
            .put("/admin/events/" + event.getId() + "/volunteers/" + volunteer.getId() + "/workshop")
            .then()
            .statusCode(200);
        var reloaded = volunteerRepository.findById(volunteer.getId()).orElseThrow();
        assertThat(reloaded.getDefaultWorkshopType()).isEqualTo(WorkshopType.ROBOTICS);
        assertThat(
            volunteerService.findParticipation(reloaded, event).orElseThrow().getEffectiveWorkshopType()
        ).isEqualTo(WorkshopType.LEGO_SPIKE);
        assertThat(adminPage("/admin/events/" + event.getId() + "/volunteers")).contains(
            "moved for this event",
            "data-event-workshop=\"" + volunteer.getId() + "\""
        );
        assertThat(adminPage("/admin/volunteers")).contains(
            "data-volunteer-default-workshop=\"" + volunteer.getId() + "\""
        );

        // a new default workshop: the past event keeps the workshop where the volunteer was, the moved one stays
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("workshopType", "VIDEO_GAMES"))
            .put("/admin/volunteers/" + volunteer.getId() + "/default-workshop")
            .then()
            .statusCode(200);
        reloaded = volunteerRepository.findById(volunteer.getId()).orElseThrow();
        assertThat(reloaded.getDefaultWorkshopType()).isEqualTo(WorkshopType.VIDEO_GAMES);
        assertThat(
            volunteerService.findParticipation(reloaded, past).orElseThrow().getEffectiveWorkshopType()
        ).isEqualTo(WorkshopType.ROBOTICS);
        assertThat(
            volunteerService.findParticipation(reloaded, event).orElseThrow().getEffectiveWorkshopType()
        ).isEqualTo(WorkshopType.LEGO_SPIKE);

        // back to the default one for the active event, then a feedback: it keeps the workshop of that day
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of())
            .put("/admin/events/" + event.getId() + "/volunteers/" + volunteer.getId() + "/workshop")
            .then()
            .statusCode(200);
        volunteerService.saveFeedback(reloaded, event, 4, "Super");
        volunteerService.setDefaultWorkshop(volunteer.getId(), WorkshopType.FIRST_PROGRAMMING);
        reloaded = volunteerRepository.findById(volunteer.getId()).orElseThrow();
        assertThat(
            volunteerService.findParticipation(reloaded, event).orElseThrow().getEffectiveWorkshopType()
        ).isEqualTo(WorkshopType.VIDEO_GAMES);
    }

    @Test
    void the_events_board_should_ask_before_a_check_in_is_undone() {
        activeEvent();
        assertThat(adminPage("/admin/events")).contains(
            "id=\"undo-checkin-dialog\"",
            "Keep checked in",
            "confirmUndoCheckIn("
        );
    }

    @Test
    void volunteer_should_answer_and_choose_a_meal_with_their_personal_link() {
        var event = activeEvent();
        var volunteer = createVolunteer("link-volunteer@test.org");
        var salad = volunteerService.addMealOption(event, "Salade");
        createdMealOptionIds.add(salad.getId());
        var link = "/volunteers/" + volunteer.getEmailSignature();

        // « I'm coming » without a period: asked again
        given()
            .redirects()
            .follow(false)
            .formParam("attending", "true")
            .post(link + "/participation")
            .then()
            .statusCode(302)
            .header("Location", org.hamcrest.Matchers.endsWith("?noPeriod=true"));
        assertThat(volunteerService.findParticipation(volunteer, event)).isEmpty();
        // the afternoon only
        given()
            .redirects()
            .follow(false)
            .formParam("attending", "true")
            .formParam("afternoon", "true")
            .post(link + "/participation")
            .then()
            .statusCode(302);
        var answer = volunteerService.findParticipation(volunteer, event).orElseThrow();
        assertThat(answer.getMorning()).isFalse();
        assertThat(answer.getAfternoon()).isTrue();
        assertThat(answer.isComingFor(true)).isFalse();
        assertThat(answer.isComingFor(false)).isTrue();
        given()
            .redirects()
            .follow(false)
            .formParam("mealOptionId", salad.getId())
            .post(link + "/meal")
            .then()
            .statusCode(302);
        given()
            .redirects()
            .follow(false)
            .formParam("diet", "VEGETARIAN")
            .formParam("allergies", "GLUTEN")
            .post(link + "/diet")
            .then()
            .statusCode(302);

        var participation = volunteerService.findParticipation(volunteer, event).orElseThrow();
        assertThat(participation.getAttending()).isTrue();
        assertThat(participation.getMealOption().getLabel()).isEqualTo("Salade");
        var updated = volunteerRepository.findById(volunteer.getId()).orElseThrow();
        assertThat(updated.getDiet()).isEqualTo(Volunteer.Diet.VEGETARIAN);
        assertThat(updated.getAllergies()).containsExactly(Volunteer.Allergy.GLUTEN);
        assertThat(given().get(link).then().statusCode(200).extract().asString()).contains("Salade");
        given().get("/volunteers/unknown-signature").then().statusCode(404);
    }

    @Test
    void sendEmail_should_email_every_volunteer_with_the_message_written_by_the_admin() {
        var volunteer = createVolunteer("email-volunteer@test.org");

        var count = given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(Map.of("audience", "ALL", "subject", "Hello {firstName}", "body", "Message for {firstName}"))
            .post("/admin/volunteers/send-email")
            .then()
            .statusCode(201)
            .extract()
            .jsonPath()
            .getInt("count");

        assertThat(count).isGreaterThanOrEqualTo(1);
        var captor = ArgumentCaptor.forClass(Email.class);
        // one email per volunteer, sent asynchronously
        verify(emailService, timeout(5000).times(count)).sendEmail(captor.capture());
        assertThat(captor.getAllValues())
            .filteredOn(email -> email.to().getAddress().equals(volunteer.getEmail()))
            .singleElement()
            .satisfies(email -> {
                assertThat(email.type()).isEqualTo(EmailType.VOLUNTEER_ALL);
                assertThat(email.subjectOverride()).contains("Hello Test");
            });
    }

    @Test
    void volunteers_pages_should_require_admin_authentication() {
        given()
            .redirects()
            .follow(false)
            .get("/admin/volunteers")
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
    }

    @Test
    void email_templates_should_save_and_reset_the_texts() {
        given()
            .spec(adminSession())
            .redirects()
            .follow(false)
            .formParam("subject", "Merci {firstName} !")
            .formParam("heading", "Merci !")
            .formParam("body", "Custom thanks {firstName}\n[Ma page]({link})")
            .post("/admin/email-templates/VOLUNTEER_CHECKED_IN")
            .then()
            .statusCode(302);

        assertThat(emailTemplateService.effective(EmailType.VOLUNTEER_CHECKED_IN).subject()).isEqualTo(
            "Merci {firstName} !"
        );
        assertThat(emailTemplateService.effective(EmailType.VOLUNTEER_CHECKED_IN).body()).isEqualTo(
            "Custom thanks {firstName}\n[Ma page]({link})"
        );
        assertThat(adminPage("/admin/email-templates")).contains("Merci {firstName} !", "customized");

        given()
            .spec(adminSession())
            .redirects()
            .follow(false)
            .post("/admin/email-templates/VOLUNTEER_CHECKED_IN/reset")
            .then()
            .statusCode(302);
        assertThat(emailTemplateService.isCustomized(EmailType.VOLUNTEER_CHECKED_IN)).isFalse();
    }

    private Volunteer createVolunteer(String email) {
        createdVolunteerEmails.add(email);
        return volunteerService.save(null, VolunteerForm.of("Test", "Volunteer", email));
    }

    private Event activeEvent() {
        return eventRepository.findByActiveIsTrue().orElseGet(() -> {
            var event = new Event();
            event.setTitle("Active test event");
            event.setDescription("Test Description");
            event.setActive(true);
            event.setDate(LocalDate.now().plusDays(10));
            event = eventRepository.save(event);
            createdEventIds.add(event.getId());
            return event;
        });
    }

    private String adminPage(String path) {
        return given().spec(adminSession()).get(path).then().statusCode(200).extract().asString();
    }

    private RequestSpecification adminSession() {
        return TestSessions.admin();
    }
}
