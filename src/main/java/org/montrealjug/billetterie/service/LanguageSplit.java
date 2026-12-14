// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.ui.Utils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Once, at startup: the « Français / English » titles and descriptions of the events and workshops saved before the
 * English columns are split into `title` / `titleEn` and `description` / `descriptionEn`. A split that is only guessed
 * (no « / » in the title, no « [English] » line nor a French then English paragraph in the description) keeps the
 * text in French and is marked « to check » for the admins.
 */
@Service
public class LanguageSplit {

    private static final Logger LOGGER = LoggerFactory.getLogger(LanguageSplit.class);

    private final EventRepository eventRepository;
    private final ActivityRepository activityRepository;

    LanguageSplit(EventRepository eventRepository, ActivityRepository activityRepository) {
        this.eventRepository = eventRepository;
        this.activityRepository = activityRepository;
    }

    /** French and English texts; `sure` false: to check by an admin. */
    public record Texts(String french, String english, boolean sure) {}

    @EventListener(ApplicationReadyEvent.class)
    @org.springframework.core.annotation.Order(1)
    @Transactional
    public void splitTheOldTexts() {
        var events = eventRepository.findByLanguagesSplitFalse();
        events.forEach(LanguageSplit::split);
        eventRepository.saveAll(events);
        var activities = activityRepository.findByLanguagesSplitFalse();
        activities.forEach(LanguageSplit::split);
        activityRepository.saveAll(activities);
        if (!events.isEmpty() || !activities.isEmpty()) {
            LOGGER.info(
                "French / English split: {} event(s), {} workshop(s), {} to check",
                events.size(),
                activities.size(),
                events.stream().filter(Event::isTranslationToCheck).count() +
                    activities.stream().filter(Activity::isTranslationToCheck).count()
            );
        }
    }

    static void split(Event event) {
        event.keepTheOriginalTexts();
        var title = title(event.getTitle());
        var description = description(event.getDescription());
        event.setTitle(title.french());
        event.setTitleEn(title.english());
        event.setDescription(description.french());
        event.setDescriptionEn(description.english());
        event.setTranslationToCheck(!title.sure() || !description.sure());
        event.setLanguagesSplit(true);
    }

    static void split(Activity activity) {
        activity.keepTheOriginalTexts();
        var title = title(activity.getTitle());
        var description = description(activity.getDescription());
        activity.setTitle(title.french());
        activity.setTitleEn(title.english());
        activity.setDescription(description.french());
        activity.setDescriptionEn(description.english());
        activity.setTranslationToCheck(!title.sure() || !description.sure());
        activity.setLanguagesSplit(true);
    }

    // « Français / English » (the first « / » outside parentheses), else the French title alone
    static Texts title(String title) {
        var parts = Utils.bilingual(title);
        return parts != null ? new Texts(parts[0], parts[1], true) : new Texts(title, null, false);
    }

    // a « [English] » line, else two halves of paragraphs that read French then English, else French alone
    static Texts description(String description) {
        if (description == null || description.isBlank()) {
            return new Texts(description, null, false);
        }
        var parts = Utils.bilingualDescription(description);
        if (parts == null) {
            parts = Utils.bilingualEventDescription(description);
        }
        if (parts != null) {
            return new Texts(parts[0], parts[1], true);
        }
        var halves = DefaultWorkshopService.halves(description);
        if (halves != null && readsFrench(halves[0]) && readsEnglish(halves[1])) {
            return new Texts(halves[0], halves[1], true);
        }
        return new Texts(description, null, false);
    }

    private static final List<String> FRENCH_WORDS = List.of("le", "la", "les", "des", "et", "est", "votre", "une");
    private static final List<String> ENGLISH_WORDS = List.of("the", "and", "your", "is", "with", "a", "of", "to");

    // more common French words than English ones
    static boolean readsFrench(String text) {
        return frenchMinusEnglishWords(text) > 0;
    }

    // more common English words than French ones (a date or a link alone reads neither: it stays in French)
    static boolean readsEnglish(String text) {
        return frenchMinusEnglishWords(text) < 0;
    }

    private static long frenchMinusEnglishWords(String text) {
        var words = Arrays.asList(text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+"));
        return (
            words.stream().filter(FRENCH_WORDS::contains).count() -
            words.stream().filter(ENGLISH_WORDS::contains).count()
        );
    }
}
