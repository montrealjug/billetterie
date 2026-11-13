// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.LocalTime;

// a workshop that every new event gets (Events › Defaults): copied into the event, on its date, when it is created
@Entity
public class DefaultWorkshop {

    public static final int MAX_TITLE = 255;
    public static final int MAX_IMAGE_URL = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // the time of the day: the date is the one of the event
    @Column(nullable = false)
    private LocalTime startTime;

    // French and English: the workshop of an event gets "titre / title" and "description [English] description",
    // shown by the language tab of the public pages (see `Utils.bilingual`); the English part is optional
    @Column(nullable = false, length = MAX_TITLE)
    private String titleFr;

    @Column(length = MAX_TITLE)
    private String titleEn;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String descriptionFr;

    @Column(columnDefinition = "TEXT")
    private String descriptionEn;

    private int maxParticipants;
    private int maxWaitingQueue;

    // null: recognized from the title
    @Enumerated(EnumType.STRING)
    private WorkshopType workshopType;

    // null: the default of the type
    private Integer minVolunteers;

    // the ages of the children (null: the ones of the workshop type, else every child)
    private Integer minAge;
    private Integer maxAge;

    // an https image; null: the image of the workshop on the site, else the default one
    @Column(length = MAX_IMAGE_URL)
    private String imageUrl;

    public Long getId() {
        return id;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public String getTitleFr() {
        return titleFr;
    }

    public void setTitleFr(String titleFr) {
        this.titleFr = titleFr;
    }

    public String getTitleEn() {
        return titleEn;
    }

    public void setTitleEn(String titleEn) {
        this.titleEn = titleEn;
    }

    public String getDescriptionFr() {
        return descriptionFr;
    }

    public void setDescriptionFr(String descriptionFr) {
        this.descriptionFr = descriptionFr;
    }

    public String getDescriptionEn() {
        return descriptionEn;
    }

    public void setDescriptionEn(String descriptionEn) {
        this.descriptionEn = descriptionEn;
    }

    // the title of the workshops of the events: "titre / title"
    @Transient
    public String getTitle() {
        return titleEn == null || titleEn.isBlank() ? titleFr : titleFr + " / " + titleEn;
    }

    // the description of the workshops of the events: French, an "[English]" line, English
    @Transient
    public String getDescription() {
        return descriptionEn == null || descriptionEn.isBlank()
            ? descriptionFr
            : descriptionFr + "\n\n[English]\n\n" + descriptionEn;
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

    public WorkshopType getWorkshopType() {
        return workshopType;
    }

    public void setWorkshopType(WorkshopType workshopType) {
        this.workshopType = workshopType;
    }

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

    public Integer getMinVolunteers() {
        return minVolunteers;
    }

    public void setMinVolunteers(Integer minVolunteers) {
        this.minVolunteers = minVolunteers;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
