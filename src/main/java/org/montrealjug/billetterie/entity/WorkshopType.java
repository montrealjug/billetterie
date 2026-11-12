// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

// the kinds of workshop, the same at every event (each event has them in the morning and in the afternoon)
public enum WorkshopType {
    FIRST_PROGRAMMING(
        "Première programmation (5-7 ans)",
        3,
        List.of("premiere programmation", "first programming"),
        5,
        7
    ),
    ROBOTICS("Robotique mBot (8-10 ans)", 3, List.of("mbot", "robotique", "robotics"), 8, 10),
    LEGO_SPIKE("Lego Spike Prime (10-12 ans)", 2, List.of("lego", "spike"), 10, 12),
    VIDEO_GAMES("Jeux vidéo (12-14 ans)", 2, List.of("jeux video", "video game"), 12, 14);

    private final String label;
    // minimum number of volunteers needed by a workshop of this type
    private final int defaultMinVolunteers;
    // lower case, without accents: to recognize the type of an activity from its title
    private final List<String> titleKeywords;
    // the ages of the children of the workshop
    private final int minAge;
    private final int maxAge;

    WorkshopType(String label, int defaultMinVolunteers, List<String> titleKeywords, int minAge, int maxAge) {
        this.label = label;
        this.defaultMinVolunteers = defaultMinVolunteers;
        this.titleKeywords = titleKeywords;
        this.minAge = minAge;
        this.maxAge = maxAge;
    }

    public int minAge() {
        return minAge;
    }

    public int maxAge() {
        return maxAge;
    }

    /**
     * A child born in `yearOfBirth` can join the workshop in `eventYear`: only the year of birth is known, so the age
     * reached in the year of the event is from `minAge` to `maxAge` + 1 (a child of 10 on the event day may turn 11
     * later that year).
     */
    public boolean accepts(int yearOfBirth, int eventYear) {
        var age = eventYear - yearOfBirth;
        return age >= minAge && age <= maxAge + 1;
    }

    public String label() {
        return label;
    }

    public int defaultMinVolunteers() {
        return defaultMinVolunteers;
    }

    // for activities created before the types existed, or without a chosen type
    public static Optional<WorkshopType> fromTitle(String title) {
        if (title == null) {
            return Optional.empty();
        }
        var normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
            .filter(type -> type.titleKeywords.stream().anyMatch(normalized::contains))
            .findFirst();
    }
}
