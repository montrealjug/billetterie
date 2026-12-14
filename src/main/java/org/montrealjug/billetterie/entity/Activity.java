// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;

@Entity
public class Activity implements Comparable<Activity> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private LocalDateTime startTime;
    private String title;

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

    private int maxParticipants;
    private int maxWaitingQueue;

    // null: recognized from the title (see `getEffectiveWorkshopType`)
    @Enumerated(EnumType.STRING)
    private WorkshopType workshopType;

    // null: the default of the workshop type
    private Integer minVolunteers;

    // the ages of the children (null: the ones of the workshop type, else every child)
    private Integer minAge;
    private Integer maxAge;

    // an https image chosen by an admin (Defaults, Edit); null: the image of the site for this workshop
    @Column(length = 500)
    private String imageUrl;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "activity", orphanRemoval = true)
    private SortedSet<ActivityParticipant> participants = new TreeSet<>();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Event event;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public WorkshopType getWorkshopType() {
        return workshopType;
    }

    public void setWorkshopType(WorkshopType workshopType) {
        this.workshopType = workshopType;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Integer getMinVolunteers() {
        return minVolunteers;
    }

    public void setMinVolunteers(Integer minVolunteers) {
        this.minVolunteers = minVolunteers;
    }

    // the chosen type, or the one recognized from the title
    @Transient
    public Optional<WorkshopType> getEffectiveWorkshopType() {
        return workshopType != null ? Optional.of(workshopType) : WorkshopType.fromTitle(title);
    }

    // the chosen minimum, or the default of the workshop type (0 when unknown)
    @Transient
    public Integer getMinAge() {
        return minAge;
    }

    public void setMinAge(Integer minAge) {
        this.minAge = minAge;
    }

    public Integer getMaxAge() {
        return maxAge;
    }

    public void setMaxAge(Integer maxAge) {
        this.maxAge = maxAge;
    }

    /** The youngest age of the workshop: its own, else the one of its type; null: no limit. */
    public Integer getEffectiveMinAge() {
        return minAge != null ? minAge : getEffectiveWorkshopType().map(WorkshopType::minAge).orElse(null);
    }

    /** The oldest age of the workshop: its own, else the one of its type; null: no limit. */
    public Integer getEffectiveMaxAge() {
        return maxAge != null ? maxAge : getEffectiveWorkshopType().map(WorkshopType::maxAge).orElse(null);
    }

    /**
     * A child born in `yearOfBirth` can join: only the year of birth is known, so on the day of the event the child is
     * (year of the event - year of birth) or one year less; one of the two must be in the ages of the workshop.
     */
    public boolean acceptsBornIn(int yearOfBirth) {
        var age = ageInYearOfEvent(yearOfBirth);
        var min = getEffectiveMinAge();
        var max = getEffectiveMaxAge();
        return (min == null || age >= min) && (max == null || age - 1 <= max);
    }

    /** The age a child born in `yearOfBirth` reaches in the year of the event. */
    public int ageInYearOfEvent(int yearOfBirth) {
        return event.getDate().getYear() - yearOfBirth;
    }

    public int getEffectiveMinVolunteers() {
        if (minVolunteers != null) {
            return minVolunteers;
        }
        return getEffectiveWorkshopType().map(WorkshopType::defaultMinVolunteers).orElse(0);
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

    public int getMaxParticipants() {
        return maxParticipants;
    }

    public void setMaxParticipants(int maxParticipants) {
        this.maxParticipants = maxParticipants;
    }

    public int getMaxWaitingQueue() {
        return maxWaitingQueue;
    }

    public void setMaxWaitingQueue(int maxWaitingQueue) {
        this.maxWaitingQueue = maxWaitingQueue;
    }

    public Set<ActivityParticipant> getParticipants() {
        return participants;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public void setParticipants(Set<ActivityParticipant> participants) {
        if (participants instanceof SortedSet<ActivityParticipant> sortedParticipants) {
            this.participants = sortedParticipants;
        } else {
            this.participants = new TreeSet<>(participants);
        }
    }

    @Transient
    public List<ActivityParticipant> getNonWaitingParticipants() {
        // ensure that `ActivityParticipant` are lazy-load if needed
        return this.getParticipants().stream().limit(this.maxParticipants).toList();
    }

    @Transient
    public List<ActivityParticipant> getWaitingParticipants() {
        // ensure that `ActivityParticipant` are lazy-load if needed
        // not limited to `maxWaitingQueue`: participants registered beyond it must stay visible (and removable)
        return this.getParticipants().stream().skip(this.maxParticipants).toList();
    }

    public enum RegistrationStatus {
        OPEN,
        WAITING_LIST,
        CLOSED,
    }

    @Transient
    public RegistrationStatus getRegistrationStatus() {
        // ensure that we will lazy-load ActivityParticipant if needed
        var nbParticipants = getParticipants().size();
        final RegistrationStatus registrationStatus;
        // the status of the next registration: OPEN while a seat is left, WAITING_LIST while a waiting spot is left
        if (nbParticipants < this.maxParticipants) {
            registrationStatus = RegistrationStatus.OPEN;
        } else if (nbParticipants < this.maxParticipants + this.maxWaitingQueue) {
            registrationStatus = RegistrationStatus.WAITING_LIST;
        } else {
            registrationStatus = RegistrationStatus.CLOSED;
        }
        return registrationStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Activity activity = (Activity) o;
        return id == activity.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Transient
    public String getImagePath() {
        if (this.imageUrl != null) {
            return this.imageUrl;
        }
        if (this.id != 0) {
            return "img/activity/%d.png".formatted(this.id);
        } else {
            return "";
        }
    }

    @Override
    public int compareTo(Activity o) {
        return Long.compare(id, o.id);
    }
}
