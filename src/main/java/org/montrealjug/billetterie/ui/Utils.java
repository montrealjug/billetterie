// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Participant;

public class Utils {

    static List<PresentationActivity> toPresentationActivities(Set<Activity> activities) {
        return activities
            .stream()
            .map((Activity activity) -> toPresentationActivity(activity, true))
            .toList();
    }

    static List<PresentationActivity> toPresentationActivitiesLimitedToBooker(
        Set<Activity> activities,
        Set<Participant> bookerParticipants
    ) {
        return activities
            .stream()
            .map((Activity activity) -> toPresentationActivity(activity, bookerParticipants, true))
            .toList();
    }

    static List<PresentationActivityParticipant> toPresentationActivityParticipants(List<ActivityParticipant> aps) {
        return aps.stream().map(Utils::toPresentationParticipantActivity).toList();
    }

    static PresentationActivityParticipant toPresentationParticipantActivity(ActivityParticipant ap) {
        return new PresentationActivityParticipant(
            toPresentationActivity(ap.getActivity(), false),
            ap.getParticipant()
        );
    }

    static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // an event as shown by the events board (admins and volunteers)
    static PresentationEvent toPresentationEvent(Event event) {
        return new PresentationEvent(
            event.getId(),
            event.getTitle(),
            markdownToHtml(event.getDescription()),
            event.getDate(),
            toPresentationActivities(event.getActivities()),
            event.isActive(),
            event.getImagePath(),
            event.getLocation()
        );
    }

    static PresentationActivity toPresentationActivity(Activity activity, boolean html) {
        return new PresentationActivity(
            activity.getId(),
            activity.getTitle(),
            html ? activityDescriptionToHtml(activity) : activity.getDescription(),
            activity.getMaxParticipants(),
            activity.getMaxWaitingQueue(),
            activity.getParticipants().size(),
            activity.getWaitingParticipants().size(),
            activity.getWaitingParticipants(),
            activity.getNonWaitingParticipants(),
            activity.getRegistrationStatus(),
            activity.getStartTime().toLocalTime(),
            activity.getImagePath(),
            activity.getTitleEn(),
            activity.getEffectiveMinAge(),
            activity.getEffectiveMaxAge()
        );
    }

    static PresentationActivity toPresentationActivity(
        Activity activity,
        Set<Participant> bookerParticipants,
        boolean html
    ) {
        return new PresentationActivity(
            activity.getId(),
            activity.getTitle(),
            html ? activityDescriptionToHtml(activity) : activity.getDescription(),
            activity.getMaxParticipants(),
            activity.getMaxWaitingQueue(),
            activity.getParticipants().size(),
            activity.getWaitingParticipants().size(),
            activity
                .getWaitingParticipants()
                .stream()
                .filter(ap -> bookerParticipants.contains(ap.getParticipant()))
                .toList(),
            activity
                .getNonWaitingParticipants()
                .stream()
                .filter(ap -> bookerParticipants.contains(ap.getParticipant()))
                .toList(),
            activity.getRegistrationStatus(),
            activity.getStartTime().toLocalTime(),
            activity.getImagePath(),
            activity.getTitleEn(),
            activity.getEffectiveMinAge(),
            activity.getEffectiveMaxAge()
        );
    }

    private static final Parser MD_PARSER = Parser.builder().build();
    private static final HtmlRenderer HTML_RENDERER = HtmlRenderer.builder().softbreak("<br />").build();

    // the line between the French and the English parts of a workshop description (see `DefaultWorkshopService`)
    public static final String ENGLISH_MARKER = "[English]";
    private static final java.util.regex.Pattern ENGLISH_LINE = java.util.regex.Pattern.compile(
        "(?im)^[ \\t]*\\[\\s*english\\s*\\][ \\t]*$"
    );

    /** The French and English parts of a description, split at its "[English]" line; null without that line. */
    public static String[] bilingualDescription(String description) {
        if (description == null) {
            return null;
        }
        var matcher = ENGLISH_LINE.matcher(description);
        if (!matcher.find()) {
            return null;
        }
        return new String[] {
            description.substring(0, matcher.start()).strip(),
            description.substring(matcher.end()).strip(),
        };
    }

    // the event description: "[English]" (or "*[English] English version*") starts the English part; an optional
    // "[Français]" line starts the French one
    private static final java.util.regex.Pattern EVENT_ENGLISH_LINE = java.util.regex.Pattern.compile(
        "(?im)^[ \\t]*\\**[ \\t]*\\[\\s*(english|anglais)\\s*\\]([^\\n]*)$"
    );
    private static final java.util.regex.Pattern EVENT_FRENCH_LINE = java.util.regex.Pattern.compile(
        "(?i)^[ \\t]*\\**[ \\t]*\\[\\s*(fran[cç]ais|french)\\s*\\]([^\\n]*)(\\n|$)"
    );

    /** The French and English parts of an old event description (see `LanguageSplit`); null without English part. */
    public static String[] bilingualEventDescription(String description) {
        if (description == null) {
            return null;
        }
        var matcher = EVENT_ENGLISH_LINE.matcher(description);
        if (!matcher.find()) {
            return null;
        }
        // the text after a marker, on its line, is kept: only a « *[English] English version* » title goes
        var english = unlessVersionTitle(matcher.group(2)) + description.substring(matcher.end());
        var frenchPart = description.substring(0, matcher.start()).strip();
        var frenchLine = EVENT_FRENCH_LINE.matcher(frenchPart);
        var french = frenchLine.lookingAt()
            ? unlessVersionTitle(frenchLine.group(2)) + "\n" + frenchPart.substring(frenchLine.end())
            : frenchPart;
        return new String[] { french.strip(), english.strip() };
    }

    private static final java.util.regex.Pattern VERSION_TITLE = java.util.regex.Pattern.compile(
        "(?i)((english|french|anglais|fran[cç]ais)\\s*)?(version)?(\\s*(anglaise|fran[cç]aise|english|french))?"
    );

    // the rest of a marker line: nothing when it only says which version it is (« English version* »)
    private static String unlessVersionTitle(String rest) {
        var words = rest.replaceAll("(?i)<br\\s*/?>|&nbsp;", " ").replaceAll("[*_:.\\s-]+", " ").strip();
        return VERSION_TITLE.matcher(words).matches() ? "" : rest.replaceFirst("^[ \\t]*\\**[ \\t]*", "");
    }

    // a workshop description: its French and English columns, one part per language shown by the language of the page
    static String activityDescriptionToHtml(Activity activity) {
        if (isBlank(activity.getDescriptionEn())) {
            return activityDescriptionToHtml(activity.getDescription());
        }
        return (
            "<div data-lang=\"fr\">" +
            markdownToHtml(activity.getDescription()) +
            "</div><div data-lang=\"en\">" +
            markdownToHtml(activity.getDescriptionEn()) +
            "</div>"
        );
    }

    /** The active event as shown by the public pages: its title and description in the language of the page. */
    static PresentationEvent toPublicEvent(Event event, List<PresentationActivity> activities) {
        var english = I18n.isEnglish();
        return new PresentationEvent(
            event.getId(),
            event.title(english),
            markdownToHtml(event.description(english)),
            event.getDate(),
            activities,
            event.isActive(),
            event.getImagePath(),
            event.getLocation()
        );
    }

    // a workshop description with an "[English]" line: one part per language, shown by the language tab of the page
    static String activityDescriptionToHtml(String description) {
        var parts = bilingualDescription(description);
        if (parts == null) {
            return markdownToHtml(description);
        }
        return (
            "<div data-lang=\"fr\">" +
            markdownToHtml(parts[0]) +
            "</div><div data-lang=\"en\">" +
            markdownToHtml(parts[1]) +
            "</div>"
        );
    }

    static String markdownToHtml(String markdown) {
        Node document = MD_PARSER.parse(markdown);
        return HTML_RENDERER.render(document);
    }

    /**
     * A "Français / English" title (the workshops): its French and English parts, split at the first " / " outside
     * parentheses ("... (après midi / PM) / ..." keeps its "(après midi / PM)"); null when it has no such separator.
     */
    public static String[] bilingual(String text) {
        if (text == null) {
            return null;
        }
        var depth = 0;
        for (var i = 0; i < text.length(); i++) {
            var c = text.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && text.startsWith(" / ", i)) {
                var french = text.substring(0, i).strip();
                var english = text.substring(i + 3).strip();
                return french.isEmpty() || english.isEmpty() ? null : new String[] { french, english };
            }
        }
        return null;
    }

    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    public static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
}
