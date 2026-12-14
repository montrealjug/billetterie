// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.DefaultWorkshop;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.DefaultWorkshopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// the workshops that every new event gets (Events › Defaults), and the image address of a workshop
@Service
public class DefaultWorkshopService {

    public record Form(
        String titleFr,
        String titleEn,
        String descriptionFr,
        String descriptionEn,
        LocalTime time,
        Integer maxParticipants,
        Integer maxWaitingQueue,
        WorkshopType workshopType,
        Integer minVolunteers,
        String imageUrl,
        Integer minAge,
        Integer maxAge
    ) {}

    private final DefaultWorkshopRepository defaultWorkshopRepository;
    private final ActivityRepository activityRepository;

    public DefaultWorkshopService(
        DefaultWorkshopRepository defaultWorkshopRepository,
        ActivityRepository activityRepository
    ) {
        this.defaultWorkshopRepository = defaultWorkshopRepository;
        this.activityRepository = activityRepository;
    }

    public List<DefaultWorkshop> defaults() {
        return defaultWorkshopRepository.findAllByOrderByStartTimeAscTitleFrAsc();
    }

    public DefaultWorkshop find(long id) {
        return defaultWorkshopRepository
            .findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Default workshop not found"));
    }

    // creates (`id` null) or updates a default workshop; IllegalArgumentException with a message for the admin
    @Transactional
    public DefaultWorkshop save(Long id, Form form) {
        var workshop = id == null ? new DefaultWorkshop() : find(id);
        var title = strip(form.titleFr());
        var titleEn = strip(form.titleEn());
        var description = strip(form.descriptionFr());
        var descriptionEn = strip(form.descriptionEn());
        if (title == null || description == null) {
            throw new IllegalArgumentException("The French title and description are required");
        }
        if (
            title.length() > DefaultWorkshop.MAX_TITLE ||
            (titleEn != null && titleEn.length() > DefaultWorkshop.MAX_TITLE)
        ) {
            throw new IllegalArgumentException(
                "The title is too long (" + DefaultWorkshop.MAX_TITLE + " characters max)"
            );
        }
        if (form.time() == null) {
            throw new IllegalArgumentException("The time is required");
        }
        if (form.maxParticipants() == null || form.maxParticipants() < 1) {
            throw new IllegalArgumentException("A workshop needs at least 1 seat");
        }
        if (form.maxWaitingQueue() == null || form.maxWaitingQueue() < 0) {
            throw new IllegalArgumentException("The waiting list can't be negative");
        }
        if (form.minVolunteers() != null && form.minVolunteers() < 0) {
            throw new IllegalArgumentException("The minimum number of volunteers can't be negative");
        }
        checkAges(form.minAge(), form.maxAge());
        workshop.setTitleFr(title);
        workshop.setTitleEn(titleEn);
        workshop.setDescriptionFr(description);
        workshop.setDescriptionEn(descriptionEn);
        workshop.setStartTime(form.time());
        workshop.setMaxParticipants(form.maxParticipants());
        workshop.setMaxWaitingQueue(form.maxWaitingQueue());
        workshop.setWorkshopType(form.workshopType());
        workshop.setMinVolunteers(form.minVolunteers());
        workshop.setMinAge(form.minAge());
        workshop.setMaxAge(form.maxAge());
        workshop.setImageUrl(imageUrl(form.imageUrl()));
        return defaultWorkshopRepository.save(workshop);
    }

    @Transactional
    public void delete(long id) {
        defaultWorkshopRepository.delete(find(id));
    }

    // the workshops of an event become defaults (to start from the last event)
    @Transactional
    public int copyFrom(Event event) {
        var activities = event
            .getActivities()
            .stream()
            .sorted(Comparator.comparing(Activity::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
            .toList();
        for (var activity : activities) {
            var workshop = new DefaultWorkshop();
            // the French and English columns of the workshop (split at startup, see `LanguageSplit`)
            workshop.setTitleFr(activity.getTitle());
            workshop.setTitleEn(activity.getTitleEn());
            workshop.setDescriptionFr(activity.getDescription() == null ? "" : activity.getDescription());
            workshop.setDescriptionEn(activity.getDescriptionEn());
            workshop.setStartTime(
                activity.getStartTime() != null ? activity.getStartTime().toLocalTime() : LocalTime.of(10, 0)
            );
            workshop.setMaxParticipants(activity.getMaxParticipants());
            workshop.setMaxWaitingQueue(activity.getMaxWaitingQueue());
            workshop.setWorkshopType(activity.getWorkshopType());
            workshop.setMinVolunteers(activity.getMinVolunteers());
            workshop.setMinAge(activity.getMinAge());
            workshop.setMaxAge(activity.getMaxAge());
            workshop.setImageUrl(activity.getImageUrl());
            defaultWorkshopRepository.save(workshop);
        }
        return activities.size();
    }

    // a new event gets the default workshops, on its date; each one saved apart (new activities all have the id 0:
    // the sorted set of the event would keep only one of them)
    @Transactional
    public int addTo(Event event) {
        var defaults = defaults();
        for (var workshop : defaults) {
            var activity = new Activity();
            activity.setEvent(event);
            activity.setTitle(workshop.getTitleFr());
            activity.setTitleEn(workshop.getTitleEn());
            activity.setDescription(workshop.getDescriptionFr());
            activity.setDescriptionEn(workshop.getDescriptionEn());
            activity.setStartTime(event.getDate().atTime(workshop.getStartTime()));
            activity.setMaxParticipants(workshop.getMaxParticipants());
            activity.setMaxWaitingQueue(workshop.getMaxWaitingQueue());
            activity.setWorkshopType(workshop.getWorkshopType());
            activity.setMinVolunteers(workshop.getMinVolunteers());
            activity.setMinAge(workshop.getMinAge());
            activity.setMaxAge(workshop.getMaxAge());
            activity.setImageUrl(workshop.getImageUrl());
            activityRepository.save(activity);
        }
        return defaults.size();
    }

    // a description written in French then in English, without "[English]" line: its first half of paragraphs, then
    // the second one (an even number of paragraphs only); to check by the admin
    static String[] halves(String description) {
        var paragraphs = description.strip().split("\\R\\s*\\R");
        if (paragraphs.length < 2 || paragraphs.length % 2 != 0) {
            return null;
        }
        var half = paragraphs.length / 2;
        return new String[] {
            String.join("\n\n", java.util.Arrays.copyOfRange(paragraphs, 0, half)).strip(),
            String.join("\n\n", java.util.Arrays.copyOfRange(paragraphs, half, paragraphs.length)).strip(),
        };
    }

    /** The ages of a workshop (null: the ones of its type): from 0 to 18, the youngest first; else the reason. */
    public static void checkAges(Integer minAge, Integer maxAge) {
        if ((minAge != null && (minAge < 0 || minAge > 18)) || (maxAge != null && (maxAge < 0 || maxAge > 18))) {
            throw new IllegalArgumentException("The ages of a workshop are from 0 to 18");
        }
        if (minAge != null && maxAge != null && minAge > maxAge) {
            throw new IllegalArgumentException("The minimum age can't be over the maximum age");
        }
    }

    // an image address: https only, blank for none; IllegalArgumentException with a message for the admin
    public static String imageUrl(String value) {
        var url = strip(value);
        if (url == null) {
            return null;
        }
        if (url.length() > DefaultWorkshop.MAX_IMAGE_URL) {
            throw new IllegalArgumentException(
                "The image address is too long (" + DefaultWorkshop.MAX_IMAGE_URL + " characters max)"
            );
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid image address");
        }
        var scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") || uri.getHost() == null) {
            throw new IllegalArgumentException("The image address must start with https://");
        }
        return url;
    }

    private static String strip(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
