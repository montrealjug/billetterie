// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// a comment written by a volunteer about a child during an event; an "alert" is reported to the admins
@Entity
public class ParticipantNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Participant participant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Event event;

    // kept when the volunteer is deleted (the name stays readable)
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Volunteer author;

    @Column(nullable = false)
    private String authorName;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    // reported to the admins (⚠️ until handled)
    private boolean alert;

    // when an admin handled the alert
    private Instant resolvedTime;

    @Column(nullable = false, updatable = false)
    private Instant creationTime = Instant.now();

    public Long getId() {
        return id;
    }

    public Participant getParticipant() {
        return participant;
    }

    public void setParticipant(Participant participant) {
        this.participant = participant;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public Volunteer getAuthor() {
        return author;
    }

    public void setAuthor(Volunteer author) {
        this.author = author;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public boolean isAlert() {
        return alert;
    }

    public void setAlert(boolean alert) {
        this.alert = alert;
    }

    public Instant getResolvedTime() {
        return resolvedTime;
    }

    public void setResolvedTime(Instant resolvedTime) {
        this.resolvedTime = resolvedTime;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    // an alert not handled yet: shown with ⚠️
    @Transient
    public boolean isOpenAlert() {
        return alert && resolvedTime == null;
    }
}
