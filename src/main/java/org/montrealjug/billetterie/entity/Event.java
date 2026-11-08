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
