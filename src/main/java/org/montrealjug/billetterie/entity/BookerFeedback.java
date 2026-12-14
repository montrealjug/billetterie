// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// the feedback of a parent on an event their children came to (checked in): a rating and a comment
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "booker_email", "event_id" }))
public class BookerFeedback {

    public static final int MAX_COMMENT = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booker_email", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Booker booker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Event event;

    // 1 to 5
    @Column(nullable = false)
    private int rating;

    @Column(length = MAX_COMMENT)
    private String comment;

    @Column(nullable = false)
    private Instant updateTime = Instant.now();

    protected BookerFeedback() {
        // JPA
    }

    public BookerFeedback(Booker booker, Event event) {
        this.booker = booker;
        this.event = event;
    }

    public Long getId() {
        return id;
    }

    public Booker getBooker() {
        return booker;
    }

    public Event getEvent() {
        return event;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getUpdateTime() {
        return updateTime;
    }

    public void update(int rating, String comment, Instant now) {
        this.rating = rating;
        this.comment = comment;
        this.updateTime = now;
    }
}
