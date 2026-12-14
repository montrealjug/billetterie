// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Entity
public class Event {

    // the time zone of the events (Montréal): "today", the dates of the emails and of the receipts
    public static final ZoneId ZONE = ZoneId.of("America/Toronto");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private LocalDate date;
    private String title;
    private boolean active;

    @Column(columnDefinition = "TEXT")
    private String description;

    // the English title and description (null or blank: the French ones); `title` and `description` are in French
    private String titleEn;

    @Column(columnDefinition = "TEXT")
    private String descriptionEn;

    // false: the texts are still « Français / English » in `title` and `description` (see `LanguageSplit`)
    @org.hibernate.annotations.ColumnDefault("false")
    @Column(nullable = false)
    private boolean languagesSplit = true;

    // the French / English split was guessed: an admin checks the texts (the « To check » list of the events)
    @org.hibernate.annotations.ColumnDefault("false")
    @Column(nullable = false)
    private boolean translationToCheck;

    // the title and description as they were before the French / English split of `LanguageSplit`: never shown,
    // kept so that a split guessed wrong loses nothing (an admin can copy the text back)
    @Column(columnDefinition = "TEXT")
    private String originalTitle;

    @Column(columnDefinition = "TEXT")
    private String originalDescription;

    private String location;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private SortedSet<Activity> activities = new TreeSet<>();

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTitleEn() {
        return titleEn;
    }

    public void setTitleEn(String titleEn) {
        this.titleEn = titleEn;
    }

    public String getDescriptionEn() {
        return descriptionEn;
    }

    public void setDescriptionEn(String descriptionEn) {
        this.descriptionEn = descriptionEn;
    }

    public boolean isLanguagesSplit() {
        return languagesSplit;
    }

    public void setLanguagesSplit(boolean languagesSplit) {
        this.languagesSplit = languagesSplit;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public String getOriginalDescription() {
        return originalDescription;
    }

    // once: the texts before the first split
    public void keepTheOriginalTexts() {
        if (originalTitle == null && originalDescription == null) {
            originalTitle = getTitle();
            originalDescription = getDescription();
        }
    }

    public boolean isTranslationToCheck() {
        return translationToCheck;
    }

    public void setTranslationToCheck(boolean translationToCheck) {
        this.translationToCheck = translationToCheck;
    }

    /** The title in English when asked and written, else the French one. */
    public String title(boolean english) {
        return english && titleEn != null && !titleEn.isBlank() ? titleEn : title;
    }

    /** The description (markdown) in English when asked and written, else the French one. */
    public String description(boolean english) {
        return english && descriptionEn != null && !descriptionEn.isBlank() ? descriptionEn : description;
    }

    /** For the emails, still in both languages: « Français / English », or the French title alone. */
    public String getBilingualTitle() {
        if (title == null || titleEn == null || titleEn.isBlank() || titleEn.strip().equals(title.strip())) {
            return title;
        }
        return title + " / " + titleEn;
    }

    public SortedSet<Activity> getActivities() {
        return activities;
    }

    public void setActivities(Set<Activity> activities) {
        if (activities instanceof SortedSet<Activity> sortedActivities) {
            this.activities = sortedActivities;
        } else {
            this.activities = new TreeSet<>(activities);
        }
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Event event = (Event) o;
        return id == event.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Transient
    public String getImagePath() {
        if (this.id != 0) {
            return "img/event/%d.png".formatted(this.id);
        } else {
            return "";
        }
    }
}
