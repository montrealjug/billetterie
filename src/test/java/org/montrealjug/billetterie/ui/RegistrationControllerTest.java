// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.xml.element.NodeChildren;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Participant;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.SignatureService;
import org.montrealjug.billetterie.ui.RegistrationController.BookerCheck;
import org.montrealjug.billetterie.ui.RegistrationController.ParticipantSubmission;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = RANDOM_PORT)
class RegistrationControllerTest {

    @LocalServerPort
    private int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @AfterEach
    void tearDown() {
        // dirty trick to make the test idempotent without
        // dropping all data from the container to not impact local dev.
        // we can't use spring's @Transactional because the transaction
        // won't be committed and the data won't be available in the web layer
        // that shouldn't be done, but it will ease dev life
        // events first: their activities' participants reference the bookers' participants
        eventRepository.deleteAllById(CREATED_EVENT_IDS);
        bookerRepository.deleteAllById(CREATED_BOOKER_IDS);
        CREATED_BOOKER_IDS.clear();
        CREATED_EVENT_IDS.clear();
    }

    static final Set<String> CREATED_BOOKER_IDS = new HashSet<>();
    static final Set<Long> CREATED_EVENT_IDS = new HashSet<>();

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityParticipantRepository activityParticipantRepository;

    @MockitoBean
    SignatureService signatureService;

    @MockitoSpyBean
    EmailService emailService;

    // `EmailService.sendEmail` is `@Async`: the emails are sent after the HTTP response
    static final long EMAIL_TIMEOUT_MS = 1000;

    // Spring Boot 4 no longer processes Mockito's `@Captor` in Spring tests, so we create it explicitly
    ArgumentCaptor<Email> emailCaptor = ArgumentCaptor.forClass(Email.class);

    @Test
    void retrieveBaseUrlTest() {
        // Create a mock HttpServletRequest
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);

        // Set up the mock to return specific values
        var requestURL = new StringBuffer("http://localhost:8080/some/path");
        when(request.getRequestURL()).thenReturn(requestURL);
        when(request.getRequestURI()).thenReturn("/some/path");
        when(request.getContextPath()).thenReturn("");

        // Call the method and verify the result
        String baseUrl = RegistrationController.retrieveBaseUrl(request);
        assertEquals("http://localhost:8080", baseUrl);

        // Test with a different URL and context path
        requestURL = new StringBuffer("https://example.com/some/path");
        when(request.getRequestURL()).thenReturn(requestURL);
        when(request.getRequestURI()).thenReturn("/some/path");
        when(request.getContextPath()).thenReturn("/app");

        baseUrl = RegistrationController.retrieveBaseUrl(request);
        assertEquals("https://example.com/app", baseUrl);
    }

    @Test
    public void isSameParticipantTest() {
        // Create a Participant
        Participant participant = new org.montrealjug.billetterie.entity.Participant();
        participant.setFirstName("John");
        participant.setLastName("Doe");
        participant.setYearOfBirth(1990);

        // Test with matching submission
        ParticipantSubmission matchingSubmission = new ParticipantSubmission("John", "Doe", 1990, 1L, "signature");
        boolean result = RegistrationController.isSameParticipant(participant, matchingSubmission);
        assertTrue(result, "Should return true for matching participant");

        // Test with different first name
        ParticipantSubmission differentFirstNameSubmission = new ParticipantSubmission(
            "Jane",
            "Doe",
            1990,
            1L,
            "signature"
        );
        result = RegistrationController.isSameParticipant(participant, differentFirstNameSubmission);
        assertFalse(result, "Should return false for different first name");

        // Test with different last name
        ParticipantSubmission differentLastNameSubmission = new ParticipantSubmission(
            "John",
            "Smith",
            1990,
            1L,
            "signature"
        );
        result = RegistrationController.isSameParticipant(participant, differentLastNameSubmission);
        assertFalse(result, "Should return false for different last name");

        // Test with different year of birth
        ParticipantSubmission differentYearSubmission = new ParticipantSubmission("John", "Doe", 1991, 1L, "signature");
        result = RegistrationController.isSameParticipant(participant, differentYearSubmission);
        assertFalse(result, "Should return false for different year of birth");

        // Test case insensitivity
        ParticipantSubmission caseInsensitiveSubmission = new ParticipantSubmission(
            "JOHN",
            "DOE",
            1990,
            1L,
            "signature"
        );
        result = RegistrationController.isSameParticipant(participant, caseInsensitiveSubmission);
        assertTrue(result, "Should return true for case-insensitive match");
    }

    @Test
    void checkReturningBooker_should_return_404_if_no_booker_found_without_sending_any_email() {
        var email = "not-known-email@test.org";
        var bookerCheck = new BookerCheck(email);

        given()
            .contentType(ContentType.JSON)
            .body(bookerCheck)
            .when()
            .post("/check-returning-booker")
            .then()
            .statusCode(HttpStatus.NOT_FOUND.value());

        verify(emailService, after(EMAIL_TIMEOUT_MS).never()).sendEmail(any());
    }

    @Test
    void checkReturningBooker_should_return_204_sending_RETURNING_BOOKER_email_if_booker_known_and_confirmed() {
        var email = "returning-booker@test.org";
        createBooker(email, true);
        var bookerCheck = new BookerCheck(email);

        given()
            .contentType(ContentType.JSON)
            .body(bookerCheck)
            .when()
            .post("/check-returning-booker")
            .then()
            .statusCode(HttpStatus.NO_CONTENT.value());

        verify(emailService, timeout(EMAIL_TIMEOUT_MS)).sendEmail(emailCaptor.capture());
        assertThat(emailCaptor.getValue().type()).isSameAs(EmailType.RETURNING_BOOKER);
    }

    @Test
    void checkReturningBooker_should_return_204_sending_AFTER_REGISTRATION_email_if_booker_known_and_not_confirmed() {
        var email = "not-verified-booker@test.org";
        createBooker(email, false);
        var bookerCheck = new BookerCheck(email);

        given()
            .contentType(ContentType.JSON)
            .body(bookerCheck)
            .when()
            .post("/check-returning-booker")
            .then()
            .statusCode(HttpStatus.NO_CONTENT.value());

        verify(emailService, timeout(EMAIL_TIMEOUT_MS)).sendEmail(emailCaptor.capture());
        assertThat(emailCaptor.getValue().type()).isSameAs(EmailType.AFTER_REGISTRATION);
    }

    @Test
    void registerBooker_should_return_a_201_after_saving_booker_in_db_and_sending_AFTER_REGISTRATION_email()
        throws Exception {
        var email = "registration-booker@test.org";
        when(signatureService.signAndTrim(email)).thenReturn(SIGNATURE);
        var booker = new PresentationBooker("New", "Booker", email);
        CREATED_BOOKER_IDS.add(email);

        given()
            .contentType(ContentType.JSON)
            .body(booker)
            .when()
            .post("/register-booker")
            .then()
            .statusCode(HttpStatus.CREATED.value());

        var savedBooker = bookerRepository.findById(email);
        assertThat(savedBooker).hasValueSatisfying(b -> {
            assertThat(b.getFirstName()).isEqualTo(booker.firstName());
            assertThat(b.getLastName()).isEqualTo(booker.lastName());
            assertThat(b.getEmail()).isEqualTo(booker.email());
            assertThat(b.getEmailSignature()).isEqualTo(SIGNATURE);
            assertThat(b.getValidationTime()).isNull();
        });
        verify(emailService, timeout(EMAIL_TIMEOUT_MS)).sendEmail(emailCaptor.capture());
        assertThat(emailCaptor.getValue().type()).isSameAs(EmailType.AFTER_REGISTRATION);
    }

    @Test
    void registerBooker_should_return_a_409_without_sending_email_if_email_is_known() {
        var email = "already-registered@test.org";
        createBooker(email, false);
        var booker = new PresentationBooker("Other First Name", "Other Last Name", email);

        given()
            .contentType(ContentType.JSON)
            .body(booker)
            .when()
            .post("/register-booker")
            .then()
            .statusCode(HttpStatus.CONFLICT.value());
        verify(emailService, after(EMAIL_TIMEOUT_MS).never()).sendEmail(any());
        verifyNoInteractions(signatureService);
    }

    @Test
    void startBooking_should_display_bookers_activity_if_Booker_exists_and_an_Event_is_active() {
        // create a Booker
        var email = "start-booking@test.org";
        createBooker(email, false);
        // get the active Event (creates it if needed)
        var event = getOrCreateActiveEvent();
        // keep track of time
        var beforeCall = Instant.now();

        var htmlPath = given()
            .pathParam("signature", SIGNATURE)
            .when()
            .get("/bookings/{signature}")
            .then()
            .statusCode(HttpStatus.OK.value())
            .contentType(ContentType.HTML)
            .extract()
            .htmlPath();

        // check the title to ensure we are in the html generated by the `booker-activities.jte`
        // template
        assertThat((String) htmlPath.get("html.head.title")).isEqualTo("Event Activities");
        // check that booker validationTime has been updated
        var validatedBooker = bookerRepository
            .findById(email)
            .orElseThrow(() -> new IllegalStateException("Booker not found"));
        assertThat(validatedBooker.getValidationTime()).isBetween(beforeCall, Instant.now());
    }

    @Test
    void the_booking_page_asks_the_parent_to_agree_before_adding_a_child() {
        createBooker("agreeing-parent@test.org", true);
        getOrCreateActiveEvent();

        var page = given()
            .pathParam("signature", SIGNATURE)
            .when()
            .get("/bookings/{signature}")
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

        // the « Add » button of the popup stays disabled until the box is checked
        assertThat(page).contains(
            "id=\"responsibility\" name=\"responsibility\" required",
            "je suis responsable de sa présence à l'atelier",
            "id=\"participant-submit\" disabled"
        );
    }

    @Test
    void startBooking_should_not_update_validationTime_if_already_set() {
        // create an already validated Booker
        var email = "start-booking@test.org";
        var booker = createBooker(email, true);
        // get the active Event (creates it if needed)
        getOrCreateActiveEvent();

        var htmlPath = given()
            .pathParam("signature", SIGNATURE)
            .when()
            .get("/bookings/{signature}")
            .then()
            .statusCode(HttpStatus.OK.value())
            .contentType(ContentType.HTML)
            .extract()
            .htmlPath();

        // check the title to ensure we are in the html generated by the `booker-activities.jte`
        // template
        assertThat((String) htmlPath.get("html.head.title")).isEqualTo("Event Activities");
        // check that booker validationTime has been updated
        var validatedBooker = bookerRepository
            .findById(email)
            .orElseThrow(() -> new IllegalStateException("Booker not found"));
        // compare with millis, because we lose precision in the DB
        assertThat(validatedBooker.getValidationTime().truncatedTo(ChronoUnit.MILLIS)).isEqualTo(
            booker.getValidationTime().truncatedTo(ChronoUnit.MILLIS)
        );
    }

    @Test
    void startBooking_should_display_index_if_no_Booker_found_while_displaying_an_error_message() {
        // create an already validated Booker
        var email = "start-booking@test.org";
        createBooker(email, true);
        // get the active Event (creates it if needed)
        getOrCreateActiveEvent();

        var htmlPath = given()
            .pathParam("signature", "not-known-signature")
            .when()
            .get("/bookings/{signature}")
            .then()
            .statusCode(HttpStatus.OK.value())
            .contentType(ContentType.HTML)
            .extract()
            .htmlPath();

        // check the title to ensure we are in the html generated by the `index.jte`
        // template
        assertThat((String) htmlPath.get("html.head.title")).isEqualTo("Event List");
        // check that the error msg is present
        // not ideal because coupled to the `html` structure but will do the job for now
        var errorMsgNode = ((NodeChildren) htmlPath.get("html.body.main.div.div")).get(0);
        assertThat(errorMsgNode.getAttribute("id")).isEqualTo("main-error-message");
    }

    @Test
    void startBooking_should_display_index_without_error_msg_if_Booker_found_but_no_Event_is_active() {
        // create an already validated Booker
        var email = "start-booking@test.org";
        createBooker(email, true);
        // get the active Event (creates it if needed)
        var event = getOrCreateActiveEvent();
        // a little dirty, but easy way to stay idempotent while testing without an active Event
        try {
            event.setActive(false);
            eventRepository.save(event);
            var htmlPath = given()
                .pathParam("signature", SIGNATURE)
                .when()
                .get("/bookings/{signature}")
                .then()
                .statusCode(HttpStatus.OK.value())
                .contentType(ContentType.HTML)
                .extract()
                .htmlPath();

            // check the title to ensure we are in the html generated by the `index.jte`
            // template
            assertThat((String) htmlPath.get("html.head.title")).isEqualTo("Event List");
            // check that the error msg is not present
            // not ideal because coupled to the `html` structure but will do the job for now
            var errorMsgNode = ((NodeChildren) htmlPath.get("html.body.main.div")).get(0);
            assertThat(errorMsgNode.getAttribute("id")).isNotEqualTo("main-error-message");
        } finally {
            // restore the active state of the Event
            event.setActive(true);
            eventRepository.save(event);
        }
    }

    @Test
    void the_confirmation_email_adds_the_event_to_the_calendars_and_the_family_gets_its_ics_file() {
        var email = "calendar-parent@test.org";
        createBooker(email, true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();

        given()
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Léa", "Calendrier", 2018, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.OK.value());

        // the confirmation email: the Google, Outlook and .ics buttons
        verify(emailService, timeout(5000)).sendEmail(emailCaptor.capture());
        var calendar = emailCaptor.getValue().blocks().get("calendar");
        assertThat(calendar.html()).contains(
            "https://calendar.google.com/calendar/render?action=TEMPLATE",
            "https://outlook.live.com/calendar/0/deeplink/compose",
            "/bookings/" + SIGNATURE + "/calendar/" + event.getId() + ".ics"
        );

        var response = given()
            .when()
            .get("/bookings/{signature}/calendar/{eventId}.ics", SIGNATURE, event.getId())
            .then()
            .statusCode(HttpStatus.OK.value())
            .contentType("text/calendar")
            .header("Content-Disposition", org.hamcrest.Matchers.containsString("attachment"))
            .extract()
            .asString();
        assertThat(response)
            .contains("BEGIN:VEVENT", "SUMMARY:Devoxx4Kids Québec", "Léa – ")
            .doesNotContain(SIGNATURE + "@");
        // an unknown personal link: nothing
        given()
            .when()
            .get("/bookings/{signature}/calendar/{eventId}.ics", "unknown-signature", event.getId())
            .then()
            .statusCode(HttpStatus.NOT_FOUND.value());
    }

    @Test
    void registerParticipants_should_ignore_a_participant_already_registered_in_the_activity() {
        var email = "register-twice@test.org";
        createBooker(email, true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();
        var participant = new ParticipantSubmission("Twice", "Registered", 2018, activityId, SIGNATURE);

        // first submission, then the same one again (double submit, stale page, etc.)
        for (var i = 0; i < 2; i++) {
            given()
                .contentType(ContentType.JSON)
                .body(List.of(participant))
                .when()
                .post("/events/{eventId}/registerParticipants", event.getId())
                .then()
                .statusCode(HttpStatus.OK.value());
        }

        var registrations = activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
            event.getId(),
            email
        );
        assertThat(registrations).hasSize(1);
    }

    @Test
    void registerParticipants_should_validate_each_participant() {
        createBooker("register-invalid@test.org", true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();
        var valid = new ParticipantSubmission("Valid", "Participant", 2018, activityId, SIGNATURE);
        var blankFirstName = new ParticipantSubmission(" ", "Participant", 2018, activityId, SIGNATURE);

        given()
            .contentType(ContentType.JSON)
            .body(List.of(valid, blankFirstName))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value());

        assertThat(
            activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                event.getId(),
                "register-invalid@test.org"
            )
        ).isEmpty();
    }

    @Test
    void registerParticipants_should_explain_a_refused_year_or_an_empty_field() {
        createBooker("register-old@test.org", true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();
        var thisYear = LocalDate.now(Event.ZONE).getYear();

        // an adult: refused, with the limits in the message (not the technical one of the validation)
        given()
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Grown", "Up", thisYear - 26, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body(
                "message",
                equalTo("L'année de naissance doit être entre %d et %d.".formatted(thisYear - 18, thisYear))
            );
        // in the language of the page (the fetch carries the `lang` cookie)
        given()
            .cookie("lang", "en")
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Grown", "Up", thisYear - 26, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body(
                "message",
                equalTo("The year of birth must be between %d and %d.".formatted(thisYear - 18, thisYear))
            );
        given()
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission(" ", "Empty", 2018, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.BAD_REQUEST.value())
            .body("message", equalTo("Merci de remplir tous les champs."));
        // the booking page has the same limits
        // (it shows the form only while an event is active: the test DB may have none)
        getOrCreateActiveEvent();
        var page = given().pathParam("signature", SIGNATURE).get("/bookings/{signature}").then().extract().asString();
        assertThat(page).contains("min=\"" + (thisYear - 18) + "\" max=\"" + thisYear + "\"");
    }

    @Test
    void removeParticipant_should_return_404_for_a_participant_never_registered() {
        createBooker("remove-unknown@test.org", true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();
        // registered by someone, so the activity is not empty
        given()
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Known", "Participant", 2018, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.OK.value());

        given()
            .contentType(ContentType.JSON)
            .body(new ParticipantSubmission("Never", "Submitted", 2018, activityId, SIGNATURE))
            .when()
            .delete("/events/{eventId}/removeParticipant", event.getId())
            .then()
            .statusCode(HttpStatus.NOT_FOUND.value())
            .body("message", equalTo("Participant not found"));
    }

    @Test
    void participantSubmission_toString_should_not_leak_the_booker_signature() {
        var participant = new ParticipantSubmission("First", "Last", 2018, 42L, "secret-signature");

        assertThat(participant.toString()).doesNotContain("secret-signature").contains("First", "Last", "42");
    }

    @Test
    void confirmBookerDeletion_should_only_display_a_confirmation() {
        createBooker("delete-confirm@test.org", false);

        var html = given()
            .when()
            .get("/bookings/{signature}/delete", SIGNATURE)
            .then()
            .statusCode(HttpStatus.OK.value())
            .contentType(ContentType.HTML)
            .extract()
            .asString();

        assertThat(html).contains("delete-confirm@test.org").contains("action=\"/bookings/signature/delete\"");
        // a GET (e.g. a mail scanner opening the link) must not delete anything
        assertTrue(bookerRepository.existsById("delete-confirm@test.org"));
    }

    @Test
    void deleteBooker_should_delete_a_booker_without_registrations() {
        createBooker("delete-me@test.org", true);

        var html = given()
            .when()
            .post("/bookings/{signature}/delete", SIGNATURE)
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

        assertThat(html).contains("a été supprimée de notre système");
        assertFalse(bookerRepository.existsById("delete-me@test.org"));
    }

    @Test
    void deleteBooker_should_keep_a_booker_with_registrations() {
        createBooker("delete-registered@test.org", true);
        var event = createEventWithActivity();
        var activityId = event.getActivities().getFirst().getId();
        given()
            .contentType(ContentType.JSON)
            .body(List.of(new ParticipantSubmission("Registered", "Child", 2018, activityId, SIGNATURE)))
            .when()
            .post("/events/{eventId}/registerParticipants", event.getId())
            .then()
            .statusCode(HttpStatus.OK.value());

        var html = given()
            .when()
            .post("/bookings/{signature}/delete", SIGNATURE)
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

        assertThat(html).contains("ne peut pas être supprimée");
        assertTrue(bookerRepository.existsById("delete-registered@test.org"));
    }

    @Test
    void deleteBooker_should_handle_an_unknown_signature() {
        var html = given()
            .when()
            .post("/bookings/{signature}/delete", "unknown-signature")
            .then()
            .statusCode(HttpStatus.OK.value())
            .extract()
            .asString();

        assertThat(html).contains("(ou plus) dans notre système");
    }

    private Event createEventWithActivity() {
        var event = new Event();
        event.setTitle("Test Event (not active)");
        event.setDescription("Test Description");
        event.setDate(LocalDate.now());
        var activity = new Activity();
        activity.setTitle("Test Activity");
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.now().plusMinutes(1L));
        activity.setMaxParticipants(12);
        activity.setMaxWaitingQueue(12);
        event.getActivities().add(activity);
        event = eventRepository.save(event);
        CREATED_EVENT_IDS.add(event.getId());
        return event;
    }

    private Event getOrCreateActiveEvent() {
        var activeEvent = eventRepository.findByActiveIsTrue().orElseGet(() -> {
            var event = new Event();
            event.setTitle("Test Event");
            event.setDescription("Test Description");
            event.setActive(true);
            event.setDate(LocalDate.now());
            event = eventRepository.save(event);
            CREATED_EVENT_IDS.add(event.getId());
            return event;
        });

        if (activeEvent.getActivities().isEmpty()) {
            // add an Activity to the active Event
            var activity = new Activity();
            activity.setTitle("Test Activity");
            activity.setDescription("Test Description");
            activity.setEvent(activeEvent);
            activity.setStartTime(LocalDateTime.now().plusMinutes(1L));
            activity.setMaxParticipants(12);
            activity.setMaxWaitingQueue(123);
            activeEvent.getActivities().add(activity);
            activeEvent = eventRepository.save(activeEvent);
        }
        return activeEvent;
    }

    static final String SIGNATURE = "signature";

    Booker createBooker(String email, boolean verified) {
        var booker = new Booker();
        booker.setFirstName("For test");
        booker.setLastName("Booker");
        booker.setEmail(email);
        booker.setEmailSignature(SIGNATURE);
        if (verified) {
            booker.setValidationTime(Instant.now());
        }
        CREATED_BOOKER_IDS.add(email);
        return bookerRepository.save(booker);
    }
}
