// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.DefaultWorkshop;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.DefaultWorkshopRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * At startup, after `LanguageSplit`: the ages written in the titles of the workshops (« Atelier Lego - 10 à 12 ans »,
 * « Lego Workshop - Ages 10 to 12 ») move to their configuration (min and max ages, when not set yet), and the titles
 * lose them: the public pages show the ages of the configuration. Nothing to do once the titles are clean.
 */
@Service
public class WorkshopTitleAges {

    private static final Logger LOGGER = LoggerFactory.getLogger(WorkshopTitleAges.class);

    // « - 10 à 12 ans », « (5-7 ans) »
    private static final Pattern FRENCH = Pattern.compile(
        "\\s*[-–]?\\s*(?:de\\s+)?(\\d{1,2})\\s*(?:à|-)\\s*(\\d{1,2})\\s*ans\\b",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    // « - Ages 8 to 10 », « - 5 to 7 yo »
    private static final Pattern ENGLISH = Pattern.compile(
        "\\s*[-–]?\\s*(?:ages?\\s+)?(\\d{1,2})\\s*to\\s*(\\d{1,2})(?:\\s*(?:yo|years?(?:\\s+old)?))?\\b",
        Pattern.CASE_INSENSITIVE
    );

    private final ActivityRepository activityRepository;
    private final DefaultWorkshopRepository defaultWorkshopRepository;

    WorkshopTitleAges(ActivityRepository activityRepository, DefaultWorkshopRepository defaultWorkshopRepository) {
        this.activityRepository = activityRepository;
        this.defaultWorkshopRepository = defaultWorkshopRepository;
    }

    /** A title without its ages, and the ages it had (null: none). */
    public record Cleaned(String title, Integer minAge, Integer maxAge) {}

    static Cleaned clean(String title) {
        if (title == null) {
            return new Cleaned(null, null, null);
        }
        Integer min = null;
        Integer max = null;
        var text = title;
        for (var pattern : new Pattern[] { FRENCH, ENGLISH }) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                if (min == null) {
                    min = Integer.valueOf(matcher.group(1));
                    max = Integer.valueOf(matcher.group(2));
                }
                text = matcher.replaceAll("");
            }
        }
        if (min == null) {
            return new Cleaned(title, null, null);
        }
        text = text.replaceAll("\\(\\s*\\)", "").replaceAll("\\s{2,}", " ").replaceAll("\\s*[-–]\\s*$", "").strip();
        return new Cleaned(text.isEmpty() ? title : text, min, max);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(2)
    @Transactional
    public void moveTheAgesOutOfTheTitles() {
        var activities = new ArrayList<Activity>();
        activityRepository.findAll().forEach(activity -> {
            var french = clean(activity.getTitle());
            var english = clean(activity.getTitleEn());
            if (french.minAge() == null && english.minAge() == null) {
                return;
            }
            if (activity.getMinAge() == null && activity.getMaxAge() == null) {
                var ages = french.minAge() != null ? french : english;
                activity.setMinAge(ages.minAge());
                activity.setMaxAge(ages.maxAge());
            }
            activity.setTitle(french.title());
            activity.setTitleEn(english.title());
            activities.add(activity);
        });
        activityRepository.saveAll(activities);
        var workshops = new ArrayList<DefaultWorkshop>();
        for (var workshop : defaultWorkshopRepository.findAllByOrderByStartTimeAscTitleFrAsc()) {
            var french = clean(workshop.getTitleFr());
            var english = clean(workshop.getTitleEn());
            if (french.minAge() == null && english.minAge() == null) {
                continue;
            }
            if (workshop.getMinAge() == null && workshop.getMaxAge() == null) {
                var ages = french.minAge() != null ? french : english;
                workshop.setMinAge(ages.minAge());
                workshop.setMaxAge(ages.maxAge());
            }
            workshop.setTitleFr(french.title());
            workshop.setTitleEn(english.title());
            workshops.add(workshop);
        }
        defaultWorkshopRepository.saveAll(workshops);
        if (!activities.isEmpty() || !workshops.isEmpty()) {
            LOGGER.info(
                "Ages moved out of the titles: {} workshop(s), {} default workshop(s)",
                activities.size(),
                workshops.size()
            );
        }
    }
}
