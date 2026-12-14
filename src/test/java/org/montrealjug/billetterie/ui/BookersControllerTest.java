// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = RANDOM_PORT)
class BookersControllerTest {

    // see `src/test/resources/application.yml`
    static final String SESSION_COOKIE = "BILLETTERIE_SESSION";
    // `EmailService.sendEmail` is `@Async`: the emails are sent after the HTTP response; a maximum (the verification
    // stops as soon as the emails are there), long enough for a shared database with many bookers
    static final long EMAIL_TIMEOUT_MS = 10_000;
    // how long to wait before saying that no email was sent (`after` always waits this long)
    static final long NO_EMAIL_WAIT_MS = 1000;

    @LocalServerPort
    int port;

    @Autowired
    BookerRepository bookerRepository;

    @Autowired
    BookersController bookersController;

    @Autowired
    EventRepository eventRepository;

    @Autowired
    ActivityRepository activityRepository;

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
        // activities and events first: their participants reference the bookers' participants
        activityRepository.deleteAllById(createdActivityIds);
        eventRepository.deleteAllById(createdEventIds);
        bookerRepository.deleteAllById(createdBookerEmails);
    }

    @Test
    void sendNoParticipantReminderEmail_should_only_email_recent_bookers_without_participants_in_the_active_event() {
        var activeEvent = getOrCreateActiveEvent();
        var activity = createActivity(activeEvent);
        var activeEventDate = activeEvent.getDate() != null ? activeEvent.getDate() : LocalDate.now();
        var previousEvent = createPastEvent(activeEventDate.minusDays(30));

        // registered before the previous event: not "recent"
        var beforePreviousEvent = previousEvent
            .getDate()
            .minusDays(10)
            .atStartOfDay(ZoneId.of("America/Toronto"))
            .toInstant();
        createBooker("old-no-participant@test.org", beforePreviousEvent);
        // recent, without participant: the only one to email
        createBooker("recent-no-participant@test.org", Instant.now());
        // recent, with a participant in the active event
        var registered = createBooker("recent-with-participant@test.org", Instant.now());
        register(registered, activity, null);

        var count = given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .when()
            .post("/admin/bookers/sendNoParticipantReminderEmail")
            .then()
            .statusCode(HttpStatus.CREATED.value())
            .extract()
            .jsonPath()
            .getInt("count");

        var captor = ArgumentCaptor.forClass(Email.class);
        // one email per booker, sent asynchronously
        verify(emailService, timeout(EMAIL_TIMEOUT_MS).times(count)).sendEmail(captor.capture());
        var emailedTestBookers = captor
            .getAllValues()
            .stream()
            .filter(email -> email.type() == EmailType.NO_PARTICIPANT_REMINDER)
            .map(email -> email.to().getAddress())
            .filter(createdBookerEmails::contains)
            .toList();
        assertThat(emailedTestBookers).containsExactly("recent-no-participant@test.org");
        assertThat(count).isGreaterThanOrEqualTo(1);
    }

    @Test
    void sendNoParticipantReminderEmail_should_require_admin_authentication() {
        // an anonymous session with its CSRF token: the change is refused for the missing authentication
        given()
            .spec(TestSessions.csrf(null).spec())
            .redirects()
            .follow(false)
            .when()
            .post("/admin/bookers/sendNoParticipantReminderEmail")
            .then()
            .statusCode(302)
            .header("Location", "http://localhost:" + port + "/admin/login");
    }

    @Test
    void bookers_should_only_list_bookers_of_the_active_event_when_filtered() {
        var activeEvent = getOrCreateActiveEvent();
        var activeActivity = createActivity(activeEvent);
        var pastActivity = createActivity(createPastEvent(LocalDate.now().minusDays(30)));
        register(createBooker("active-event-booker@test.org", Instant.now()), activeActivity, null);
        register(createBooker("past-event-booker@test.org", Instant.now()), pastActivity, null);
        createBooker("no-participant-booker@test.org", Instant.now());

        var page = bookersPage("activeEventOnly=true");

        assertThat(page)
            .contains("active-event-booker@test.org")
            .doesNotContain("past-event-booker@test.org")
            .doesNotContain("no-participant-booker@test.org");
        assertThat(bookersPage("activeEventOnly=false")).contains(
            "active-event-booker@test.org",
            "past-event-booker@test.org",
            "no-participant-booker@test.org"
        );
    }

    @Test
    void contactAllBookers_should_email_everyone_but_the_blacklisted_and_optionally_the_no_shows() {
        getOrCreateActiveEvent();
        var pastActivity = createActivity(createPastEvent(LocalDate.now().minusDays(30)));
        confirm(createBooker("promo-booker@test.org", Instant.now()));
        register(confirm(createBooker("promo-no-show@test.org", Instant.now())), pastActivity, null);
        // never confirmed: maybe someone else's address
        createBooker("promo-unconfirmed@test.org", Instant.now());
        var blacklisted = confirm(createBooker("promo-blacklisted@test.org", Instant.now()));
        blacklisted.setBlacklisted(true);
        bookerRepository.save(blacklisted);
        // the recipients (the shared database has many bookers: nothing is sent)
        assertThat(testBookers(bookersController.promotionRecipients(true)))
            .contains("promo-booker@test.org", "promo-no-show@test.org")
            .doesNotContain("promo-blacklisted@test.org", "promo-unconfirmed@test.org");
        assertThat(testBookers(bookersController.promotionRecipients(false)))
            .contains("promo-booker@test.org")
            .doesNotContain("promo-no-show@test.org", "promo-blacklisted@test.org");
        // a subject and a message are required
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(java.util.Map.of("subject", " ", "body", "Hi"))
            .post("/admin/bookers/contactAllBookers")
            .then()
            .statusCode(400);
    }

    @Test
    void the_bookers_without_child_are_marked_filtered_and_contacted_first() {
        var activeEvent = getOrCreateActiveEvent();
        var activity = createActivity(activeEvent);
        // the oldest one has a child; the newer one, none
        var withChild = confirm(createBooker("marker-with-child@test.org", Instant.now().minusSeconds(60)));
        register(withChild, activity, null);
        confirm(createBooker("marker-without-child@test.org", Instant.now()));

        // the newest first, with the 🚸 marker
        var page = bookersPage("activeEventOnly=false");
        assertThat(page.indexOf("marker-without-child@test.org")).isLessThan(
            page.indexOf("marker-with-child@test.org")
        );
        assertThat(page).contains("🚸 No child");
        // the filter: only them
        assertThat(bookersPage("withoutChildOnly=true"))
            .contains("marker-without-child@test.org")
            .doesNotContain("marker-with-child@test.org");
        // « contact all »: the ones without child first
        assertThat(testBookers(bookersController.promotionRecipients(true))).containsSubsequence(
            "marker-without-child@test.org",
            "marker-with-child@test.org"
        );
    }

    @Test
    void the_bookers_whose_children_never_got_a_seat_are_contacted_first() {
        getOrCreateActiveEvent();
        // one seat: the first child gets it, the second one waits
        var pastActivity = createActivity(createPastEvent(LocalDate.now().minusDays(30)), 1);
        register(confirm(createBooker("seat-got-one@test.org", Instant.now())), pastActivity, null);
        register(confirm(createBooker("seat-waited@test.org", Instant.now().minusSeconds(60))), pastActivity, null);
        // waiting, but checked in on the day: they got a seat
        register(
            confirm(createBooker("seat-waited-came@test.org", Instant.now())),
            pastActivity,
            Instant.now().minusSeconds(3600)
        );
        // never registered a child, the newest
        confirm(createBooker("seat-never-tried@test.org", Instant.now()));

        // the ones who waited on a list first, then the newest
        assertThat(testBookers(bookersController.neverSeatedRecipients())).containsExactly(
            "seat-waited@test.org",
            "seat-never-tried@test.org"
        );
        assertThat(bookersPage("activeEventOnly=false")).contains("Contact first the bookers who never got a seat");
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(java.util.Map.of("subject", "Hi", "body", " "))
            .post("/admin/bookers/contactNeverSeatedBookers")
            .then()
            .statusCode(400);
    }

    @Test
    void the_bookers_contacted_first_do_not_get_the_same_email_again_with_all_bookers() {
        var activeEvent = getOrCreateActiveEvent();
        confirm(createBooker("first-never-seated@test.org", Instant.now()));
        var seated = confirm(createBooker("first-seated@test.org", Instant.now()));
        register(seated, createActivity(createPastEvent(LocalDate.now().minusDays(30)), 5), null);

        // ① not sent yet: ② includes everyone
        assertThat(testBookers(promotionSent("contactAllBookers"))).contains(
            "first-never-seated@test.org",
            "first-seated@test.org"
        );

        // ①: once per booker for the event, remembered
        assertThat(testBookers(promotionSent("contactNeverSeatedBookers"))).containsExactly(
            "first-never-seated@test.org"
        );
        assertThat(
            bookerRepository.findById("first-never-seated@test.org").orElseThrow().isContactedFirstFor(activeEvent)
        ).isTrue();
        assertThat(testBookers(promotionSent("contactNeverSeatedBookers"))).isEmpty();

        // ②: everyone but the ones of ①
        assertThat(testBookers(promotionSent("contactAllBookers")))
            .contains("first-seated@test.org")
            .doesNotContain("first-never-seated@test.org");
        assertThat(bookersPage("activeEventOnly=false")).contains("② Contact all bookers for the active event, but ①");
    }

    // the promotion emails a sending of the Bookers page sends: their bookers
    @SuppressWarnings("unchecked")
    private List<Booker> promotionSent(String sending) {
        org.mockito.Mockito.clearInvocations(emailService);
        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(java.util.Map.of("subject", "Hi", "body", "Come!"))
            .post("/admin/bookers/" + sending)
            .then()
            .statusCode(HttpStatus.CREATED.value());
        var captor = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(emailService, timeout(EMAIL_TIMEOUT_MS)).sendEmails(
            captor.capture(),
            any(),
            org.mockito.ArgumentMatchers.anyBoolean()
        );
        var emails = (java.util.Collection<Email>) captor.getValue();
        // the emails are sent in the background: all of them before the next sending (or the next test)
        verify(emailService, timeout(EMAIL_TIMEOUT_MS).times(emails.size())).sendEmail(any(Email.class));
        return emails
            .stream()
            .map(email -> bookerRepository.findById(email.to().getAddress()).orElseThrow())
            .toList();
    }

    @Test
    void the_active_event_shows_every_sending_in_the_order_of_the_workflow() {
        getOrCreateActiveEvent();
        var board = given().spec(adminSession()).get("/admin/events").then().statusCode(200).extract().asString();
        // from left to right: ① to ⑥, then the messages at any time; the volunteers: ① to ③
        var parents = board.substring(board.indexOf("data-parent-workflow"));
        assertThat(parents).containsSubsequence(
            "data-audience=\"NEVER_SEATED\"",
            "data-audience=\"PROMOTION\"",
            "data-audience=\"WITHOUT_CHILD\"",
            "data-audience=\"ATTENDANCE\"",
            "data-audience=\"LAST_REMINDER\"",
            "data-audience=\"CHECKED_IN\"",
            "Anytime:",
            "data-audience=\"PARTICIPANTS\"",
            "data-audience=\"WAITING_LIST\""
        );
        var volunteers = board.substring(board.indexOf("data-volunteer-workflow"));
        assertThat(volunteers).containsSubsequence(
            "data-audience=\"VOLUNTEERS_ALL\"",
            "👥 Workshops",
            "data-audience=\"VOLUNTEERS_CHECKED_IN\"",
            "data-audience=\"FEEDBACK\""
        );
        // the Bookers page: the same numbers, in the same order
        assertThat(bookersPage("activeEventOnly=false")).containsSubsequence(
            "① Contact first the bookers who never got a seat",
            "② Contact all bookers",
            "③ Contact the 🚸 bookers without child",
            "⑤ Send the last reminder"
        );
    }

    @Test
    void an_unsubscribed_booker_gets_no_announcement_and_can_subscribe_again() {
        getOrCreateActiveEvent();
        var booker = confirm(createBooker("unsubscribing@test.org", Instant.now()));
        var link = "/unsubscribe/" + booker.getEmailSignature();

        // the link of the email only shows a confirmation (mail scanners open the links)
        assertThat(given().get(link).then().statusCode(200).extract().asString()).contains("unsubscribing@test.org");
        assertThat(bookerRepository.findById(booker.getEmail()).orElseThrow().isUnsubscribed()).isFalse();

        assertThat(given().post(link).then().statusCode(200).extract().asString()).contains("data-unsubscribed");
        assertThat(bookerRepository.findById(booker.getEmail()).orElseThrow().isUnsubscribed()).isTrue();
        assertThat(testBookers(bookersController.promotionRecipients(true))).doesNotContain("unsubscribing@test.org");
        assertThat(testBookers(bookersController.neverSeatedRecipients())).doesNotContain("unsubscribing@test.org");
        assertThat(bookersPage("activeEventOnly=false")).contains("🔕");

        assertThat(
            given()
                .post(link + "/resubscribe")
                .then()
                .statusCode(200)
                .extract()
                .asString()
        ).contains("data-resubscribed");
        assertThat(testBookers(bookersController.promotionRecipients(true))).contains("unsubscribing@test.org");
        // an unknown link
        assertThat(
            given().get("/unsubscribe/unknown-signature").then().statusCode(200).extract().asString()
        ).doesNotContain("data-unsubscribed");
    }

    private Booker confirm(Booker booker) {
        booker.setValidationTime(Instant.now());
        return bookerRepository.save(booker);
    }

    private List<String> testBookers(List<Booker> bookers) {
        return bookers.stream().map(Booker::getEmail).filter(createdBookerEmails::contains).toList();
    }

    @Test
    void the_reminders_should_be_sent_with_the_texts_edited_in_the_popup() {
        var activeEvent = getOrCreateActiveEvent();
        createActivity(activeEvent);
        createBooker("edited-reminder@test.org", Instant.now());

        given()
            .spec(adminSession())
            .contentType(ContentType.JSON)
            .body(java.util.Map.of("subject", "Edited {firstName}", "body", "Edited body", "throttled", false))
            .post("/admin/bookers/sendNoParticipantReminderEmail")
            .then()
            .statusCode(HttpStatus.CREATED.value());

        var texts = ArgumentCaptor.forClass(org.montrealjug.billetterie.email.EmailTexts.class);
        verify(emailService, timeout(EMAIL_TIMEOUT_MS).atLeastOnce()).sendEmail(any(), texts.capture());
        assertThat(texts.getValue().subject()).isEqualTo("Edited {firstName}");
        assertThat(texts.getValue().body()).isEqualTo("Edited body");
    }

    @Test
    void bookers_should_only_list_bookers_whose_children_never_came_when_filtered() {
        var pastActivity = createActivity(createPastEvent(LocalDate.now().minusDays(30)));
        register(createBooker("no-show-booker@test.org", Instant.now()), pastActivity, null);
        register(createBooker("came-booker@test.org", Instant.now()), pastActivity, Instant.now());
        createBooker("never-registered-booker@test.org", Instant.now());

        var page = bookersPage("noShowOnly=true");

        assertThat(page)
            .contains("no-show-booker@test.org")
            .doesNotContain("came-booker@test.org")
            .doesNotContain("never-registered-booker@test.org");
    }

    @Test
    void bookers_should_show_check_in_and_no_show_counts_of_past_events() {
        var booker = createBooker("attendance-booker@test.org", Instant.now());
        var pastEvent = createPastEvent(LocalDate.now().minusDays(30));
        // 1 seat: the first child is seated and checked in, the second is waiting and not checked in (not a no-show)
        var smallActivity = createActivity(pastEvent, 1);
        register(booker, smallActivity, Instant.now());
        register(booker, smallActivity, null);
        // seated, not checked in: a no-show
        register(booker, createActivity(pastEvent), null);
        // upcoming event: not counted yet (explicit future date: the shared active event may be in the past)
        register(booker, createActivity(createPastEvent(LocalDate.now().plusDays(10))), null);

        assertThat(bookersPage("activeEventOnly=false")).containsPattern(
            "data-booker=\"[^\"]*attendance-booker@test.org[^\"]*\"\\s+data-checked-in=\"1\" data-not-checked-in=\"1\""
        );
    }

    @Test
    void checkInPage_should_offer_to_remove_regular_and_waiting_participants() {
        var activity = createActivity(getOrCreateActiveEvent(), 1);
        var booker = createBooker("check-in-booker@test.org", Instant.now());
        var seated = register(booker, activity, null);
        var waiting = register(booker, activity, null);

        var page = given()
            .spec(adminSession())
            .when()
            .get("/admin/bookings/" + booker.getEmailSignature())
            .then()
            .statusCode(200)
            .extract()
            .asString();

        assertThat(page).contains(
            "data-participant-id=\"" + seated.getId() + "\"",
            "data-participant-id=\"" + waiting.getId() + "\""
        );
        assertThat(page.split("remove-participant-button")).hasSize(1 + 2 + 1); // 2 buttons + the script selector
    }

    @Test
    void deleteParticipant_should_not_send_upgrade_email_when_removing_a_waiting_participant() {
        var activity = createActivity(getOrCreateActiveEvent(), 1);
        register(createBooker("seated-booker@test.org", Instant.now()), activity, null);
        var waiting = register(createBooker("waiting-booker@test.org", Instant.now()), activity, null);

        deleteParticipant(activity, waiting);

        verify(emailService, after(NO_EMAIL_WAIT_MS).never()).sendEmail(any());
        assertThat(participantRepository.findById(waiting.getId())).isPresent();
        assertThat(bookersPage("activeEventOnly=true")).doesNotContain("waiting-booker@test.org");
    }

    @Test
    void deleteParticipant_should_send_upgrade_email_to_the_first_waiting_participant_when_freeing_a_seat() {
        var activity = createActivity(getOrCreateActiveEvent(), 1);
        var seated = register(createBooker("seated-booker@test.org", Instant.now()), activity, null);
        register(createBooker("waiting-booker@test.org", Instant.now()), activity, null);

        deleteParticipant(activity, seated);

        var captor = ArgumentCaptor.forClass(Email.class);
        verify(emailService, timeout(EMAIL_TIMEOUT_MS)).sendEmail(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(EmailType.PARTICIPANT_UPGRADED);
        assertThat(captor.getValue().to().getAddress()).isEqualTo("waiting-booker@test.org");
    }

    @Test
    void deleteParticipant_should_return_404_for_a_participant_not_in_the_activity() {
        var activity = createActivity(getOrCreateActiveEvent(), 1);
        var participant = register(createBooker("seated-booker@test.org", Instant.now()), activity, null);
        var otherActivity = createActivity(getOrCreateActiveEvent(), 1);

        given()
            .spec(adminSession())
            .when()
            .delete("/admin/activities/" + otherActivity.getId() + "/participants/" + participant.getId())
            .then()
            .statusCode(HttpStatus.NOT_FOUND.value());
        verify(emailService, after(NO_EMAIL_WAIT_MS).never()).sendEmail(any());
    }

    private void deleteParticipant(Activity activity, Participant participant) {
        given()
            .spec(adminSession())
            .when()
            .delete("/admin/activities/" + activity.getId() + "/participants/" + participant.getId())
            .then()
            .statusCode(HttpStatus.NO_CONTENT.value());
    }

    private String bookersPage(String query) {
        return given()
            .spec(adminSession())
            .when()
            .get("/admin/bookers?" + query)
            .then()
            .statusCode(200)
            .extract()
            .asString();
    }

    private RequestSpecification adminSession() {
        return TestSessions.admin();
    }

    private Event getOrCreateActiveEvent() {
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

    private Event createPastEvent(LocalDate date) {
        var event = new Event();
        event.setTitle("Previous test event");
        event.setDescription("Test Description");
        event.setDate(date);
        event = eventRepository.save(event);
        createdEventIds.add(event.getId());
        return event;
    }

    private Activity createActivity(Event event) {
        return createActivity(event, 12);
    }

    private Activity createActivity(Event event, int maxParticipants) {
        var activity = new Activity();
        activity.setTitle("Test Activity");
        activity.setDescription("Test Description");
        activity.setEvent(event);
        activity.setStartTime(LocalDateTime.now().plusDays(1));
        activity.setMaxParticipants(maxParticipants);
        activity.setMaxWaitingQueue(12);
        activity = activityRepository.save(activity);
        createdActivityIds.add(activity.getId());
        return activity;
    }

    private Booker createBooker(String email, Instant creationTime) {
        var booker = new Booker();
        booker.setFirstName("For test");
        booker.setLastName("Booker");
        booker.setEmail(email);
        booker.setEmailSignature("signature-" + email);
        booker.setCreationTime(creationTime);
        createdBookerEmails.add(email);
        return bookerRepository.save(booker);
    }

    private Participant register(Booker booker, Activity activity, Instant checkInTime) {
        var participant = new Participant();
        participant.setFirstName("Registered");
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
        return participant;
    }
}
