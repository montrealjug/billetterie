// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Participant;
import org.montrealjug.billetterie.ui.PresentationActivity;
import org.montrealjug.billetterie.ui.PresentationActivityParticipant;

class CalendarLinksTest {

    @Test
    void the_entry_goes_from_the_check_in_to_the_end_of_the_parents_demonstration() {
        var entry = CalendarLinks.entry(
            event(),
            List.of(registration("Léa", LocalTime.of(10, 0), false)),
            "https://x/b"
        );

        // 10:00 in Montréal (UTC-5 in November): from 9:30 to 12:15
        assertThat(entry.start().toInstant()).isEqualTo(Instant.parse("2026-11-07T14:30:00Z"));
        assertThat(entry.end().toInstant()).isEqualTo(Instant.parse("2026-11-07T17:15:00Z"));
        assertThat(entry.title()).isEqualTo("Devoxx4Kids Québec – Atelier de novembre");
        assertThat(entry.location()).isEqualTo("Centre, Montréal");
        assertThat(entry.description()).contains("Léa – 10:00 Atelier robotique", "https://x/b");

        var google = CalendarLinks.google(entry);
        assertThat(google)
            .startsWith("https://calendar.google.com/calendar/render?action=TEMPLATE")
            .contains("&dates=20261107T143000Z/20261107T171500Z");
        assertThat(CalendarLinks.outlook(entry))
            .startsWith("https://outlook.live.com/calendar/0/deeplink/compose")
            .contains("&startdt=2026-11-07T09%3A30%3A00-05%3A00");
    }

    @Test
    void a_waiting_child_is_marked_and_the_afternoon_extends_the_entry() {
        var entry = CalendarLinks.entry(
            event(),
            List.of(registration("Léa", LocalTime.of(10, 0), false), registration("Tom", LocalTime.of(14, 0), true)),
            "https://x/b"
        );

        assertThat(entry.end().toInstant()).isEqualTo(Instant.parse("2026-11-07T21:15:00Z"));
        assertThat(entry.description()).contains("Tom – 14:00 Atelier robotique (liste d'attente / waiting list)");
        // no child: no calendar
        assertThat(CalendarLinks.entry(event(), List.of(), "https://x/b")).isNull();
    }

    @Test
    void the_ics_file_escapes_its_values_and_folds_its_long_lines() {
        var entry = CalendarLinks.entry(
            event(),
            List.of(registration("Léa", LocalTime.of(10, 0), false)),
            "https://x/b"
        );
        var ics = CalendarLinks.ics(entry, "uid@test", Instant.parse("2026-11-01T00:00:00Z"));

        assertThat(ics)
            .startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n")
            .endsWith("END:VCALENDAR\r\n")
            .contains(
                "UID:uid@test\r\n",
                "DTSTART:20261107T143000Z\r\n",
                "DTEND:20261107T171500Z\r\n",
                "LOCATION:Centre\\, Montréal\r\n"
            );
        for (var line : ics.split("\r\n")) {
            assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        }
        // a folded line goes on with a space
        assertThat(ics).contains("\r\n ");
    }

    @Test
    void the_uid_does_not_tell_the_personal_link() {
        var booker = new Booker();
        booker.setEmailSignature("secret-signature");
        var uid = CalendarLinks.uid(event(), booker);

        assertThat(uid).doesNotContain("secret").isEqualTo(CalendarLinks.uid(event(), booker));
    }

    private static Event event() {
        var event = new Event();
        event.setId(7);
        event.setTitle("Atelier de novembre");
        event.setDate(LocalDate.of(2026, 11, 7));
        event.setLocation("Centre, Montréal");
        return event;
    }

    private static PresentationActivityParticipant registration(String firstName, LocalTime time, boolean waiting) {
        var child = new Participant();
        child.setFirstName(firstName);
        child.setLastName("Exemple");
        var activityParticipant = new ActivityParticipant();
        activityParticipant.setParticipant(child);
        var activity = new PresentationActivity(
            1L,
            "Atelier robotique / Robotics Workshop",
            "",
            12,
            4,
            1,
            waiting ? 1 : 0,
            waiting ? List.of(activityParticipant) : List.of(),
            waiting ? List.of() : List.of(activityParticipant),
            null,
            time,
            null,
            null,
            null,
            null
        );
        return new PresentationActivityParticipant(activity, child);
    }
}
