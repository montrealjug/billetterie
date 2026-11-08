// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

// the kinds of workshop, the same at every event (each event has them in the morning and in the afternoon)
public enum WorkshopType {
    FIRST_PROGRAMMING("Première programmation (5-7 ans)", 3, List.of("premiere programmation", "first programming")),
    ROBOTICS("Robotique mBot (8-10 ans)", 3, List.of("mbot", "robotique", "robotics")),
    LEGO_SPIKE("Lego Spike Prime (10-12 ans)", 2, List.of("lego", "spike")),
    VIDEO_GAMES("Jeux vidéo (12-14 ans)", 2, List.of("jeux video", "video game"));

    private final String label;
    // minimum number of volunteers needed by a workshop of this type
    private final int defaultMinVolunteers;
    // lower case, without accents: to recognize the type of an activity from its title
    private final List<String> titleKeywords;

    WorkshopType(String label, int defaultMinVolunteers, List<String> titleKeywords) {
        this.label = label;
        this.defaultMinVolunteers = defaultMinVolunteers;
        this.titleKeywords = titleKeywords;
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
