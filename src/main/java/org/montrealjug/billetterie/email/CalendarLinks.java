// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.ui.PresentationActivityParticipant;
import org.montrealjug.billetterie.ui.Utils;

/**
 * The event of a family in their calendar: a Google Calendar link, an Outlook link, and an .ics file (Apple Calendar
 * and every other calendar), from the check-in before the first workshop of their children to the end of the
 * parents' demonstration after the last one.
 */
public record CalendarLinks(String google, String outlook, String ics) {
    // the check-in opens before the workshops, and the parents' demonstration ends after them (see the event text)
    static final Duration ARRIVAL_BEFORE = Duration.ofMinutes(30);
    static final Duration WORKSHOP_AND_DEMO = Duration.ofMinutes(135);

    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(
        ZoneOffset.UTC
    );

    // what the calendars show
    public record Entry(String title, ZonedDateTime start, ZonedDateTime end, String description, String location) {}

    /** The links for the children of a family at an event; null when there is no child (or no date). */
    public static CalendarLinks of(
        Event event,
        List<PresentationActivityParticipant> participants,
        Booker booker,
        String baseUrl
    ) {
        var entry = entry(event, participants, baseUrl + "/bookings/" + booker.getEmailSignature());
        if (entry == null) {
            return null;
        }
        return new CalendarLinks(
            google(entry),
            outlook(entry),
            baseUrl + "/bookings/" + booker.getEmailSignature() + "/calendar/" + event.getId() + ".ics"
        );
    }

    public static Entry entry(Event event, List<PresentationActivityParticipant> participants, String bookingsLink) {
        if (event == null || event.getDate() == null || participants == null || participants.isEmpty()) {
            return null;
        }
        var times = participants
            .stream()
            .map(p -> p.presentationActivity().time())
            .filter(Objects::nonNull)
            .sorted()
            .toList();
        if (times.isEmpty()) {
            return null;
        }
        var start = event.getDate().atTime(times.getFirst()).atZone(Event.ZONE).minus(ARRIVAL_BEFORE);
        var end = event.getDate().atTime(times.getLast()).atZone(Event.ZONE).plus(WORKSHOP_AND_DEMO);
        var lines = participants
            .stream()
            .sorted(
                Comparator.comparing(p -> p.presentationActivity().time(), Comparator.nullsLast(LocalTime::compareTo))
            )
            .map(CalendarLinks::childLine)
            .toList();
        var description =
            String.join("\n", lines) +
            "\n\nAccueil 30 min avant l'atelier / Check-in 30 min before the workshop.\n" +
            "Vos inscriptions / Your registrations: " +
            bookingsLink;
        var title = "Devoxx4Kids Québec – " + Objects.requireNonNullElse(event.getBilingualTitle(), "");
        return new Entry(title, start, end, description, Objects.requireNonNullElse(event.getLocation(), ""));
    }

    // "Léa – 10:00 Atelier robotique (liste d'attente / waiting list)": the first name only, the French title
    private static String childLine(PresentationActivityParticipant registration) {
        var activity = registration.presentationActivity();
        var titles = Utils.bilingual(activity.title());
        var line =
            registration.participant().getFirstName() +
            " – " +
            (activity.time() != null ? Utils.TIME_FORMAT.format(activity.time()) + " " : "") +
            (titles != null ? titles[0] : activity.title());
        return registration.isWaiting() ? line + " (liste d'attente / waiting list)" : line;
    }

    static String google(Entry entry) {
        return (
            "https://calendar.google.com/calendar/render?action=TEMPLATE" +
            "&text=" +
            encode(entry.title()) +
            "&dates=" +
            UTC_STAMP.format(entry.start()) +
            "/" +
            UTC_STAMP.format(entry.end()) +
            "&details=" +
            encode(entry.description()) +
            "&location=" +
            encode(entry.location())
        );
    }

    static String outlook(Entry entry) {
        return (
            "https://outlook.live.com/calendar/0/deeplink/compose?path=%2Fcalendar%2Faction%2Fcompose&rru=addevent" +
            "&subject=" +
            encode(entry.title()) +
            "&startdt=" +
            encode(entry.start().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) +
            "&enddt=" +
            encode(entry.end().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)) +
            "&body=" +
            encode(entry.description()) +
            "&location=" +
            encode(entry.location())
        );
    }

    /** The .ics file (RFC 5545) of the entry; `uid` stays the same for the same family and event. */
    public static String ics(Entry entry, String uid, Instant now) {
        var lines = List.of(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Devoxx4Kids Quebec//Billetterie//FR",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "BEGIN:VEVENT",
            "UID:" + uid,
            "DTSTAMP:" + UTC_STAMP.format(now),
            "DTSTART:" + UTC_STAMP.format(entry.start()),
            "DTEND:" + UTC_STAMP.format(entry.end()),
            "SUMMARY:" + escape(entry.title()),
            "DESCRIPTION:" + escape(entry.description()),
            "LOCATION:" + escape(entry.location()),
            "END:VEVENT",
            "END:VCALENDAR"
        );
        var ics = new StringBuilder();
        lines.forEach(line -> ics.append(fold(line)).append("\r\n"));
        return ics.toString();
    }

    // the same for a family and an event, without telling the personal link
    public static String uid(Event event, Booker booker) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(
                (event.getId() + ":" + booker.getEmailSignature()).getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(digest, 0, 16) + "@billetterie.devoxx4kids.quebec";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // the text of an .ics value: backslash, semicolon, comma and line breaks escaped
    static String escape(String value) {
        return value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r", "")
            .replace("\n", "\\n");
    }

    // lines of at most 75 octets, the next ones starting with a space (without cutting a character in two)
    static String fold(String line) {
        var folded = new StringBuilder();
        var octets = 0;
        for (var offset = 0; offset < line.length(); ) {
            var codePoint = line.codePointAt(offset);
            var character = new String(Character.toChars(codePoint));
            var size = character.getBytes(StandardCharsets.UTF_8).length;
            if (octets + size > 75) {
                folded.append("\r\n ");
                octets = 1;
            }
            folded.append(character);
            octets += size;
            offset += Character.charCount(codePoint);
        }
        return folded.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
