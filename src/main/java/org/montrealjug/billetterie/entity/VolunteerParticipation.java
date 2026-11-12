// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// a volunteer for one event: their answer (attending or not), their meal choice, and their check-in by an admin
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = { "volunteer_id", "event_id" }))
public class VolunteerParticipation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Volunteer volunteer;

    @ManyToOne(optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Event event;

    // null: the volunteer did not answer yet
    private Boolean attending;

    // the periods the volunteer comes for (their answer); null: not said (an older answer, or a check-in): both
    private Boolean morning;
    private Boolean afternoon;

    @ManyToOne
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private MealOption mealOption;

    // set by an admin on the event day
    private Instant checkInTime;

    // the kind of workshop where the volunteer helps at this event (morning and afternoon);
    // null: their default workshop type (see `effectiveWorkshopType`)
    @Enumerated(EnumType.STRING)
    private WorkshopType workshopType;

    // the volunteer's feedback on the event, 1 to 5
    private Integer feedbackRating;

    @Column(columnDefinition = "TEXT")
    private String feedbackComment;

    private Instant feedbackTime;

    private Instant updateTime = Instant.now();

    public Long getId() {
        return id;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public void setVolunteer(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public Boolean getAttending() {
        return attending;
    }

    public void setAttending(Boolean attending) {
        this.attending = attending;
    }

    public MealOption getMealOption() {
        return mealOption;
    }

    public void setMealOption(MealOption mealOption) {
        this.mealOption = mealOption;
    }

    public Instant getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(Instant checkInTime) {
        this.checkInTime = checkInTime;
    }

    public WorkshopType getWorkshopType() {
        return workshopType;
    }

    public void setWorkshopType(WorkshopType workshopType) {
        this.workshopType = workshopType;
    }

    // the workshop chosen for this event, or the volunteer's default one
    @Transient
    public WorkshopType getEffectiveWorkshopType() {
        return workshopType != null ? workshopType : volunteer.getDefaultWorkshopType();
    }

    public Integer getFeedbackRating() {
        return feedbackRating;
    }

    public String getFeedbackComment() {
        return feedbackComment;
    }

    public Instant getFeedbackTime() {
        return feedbackTime;
    }

    public static final int MAX_FEEDBACK_LENGTH = 2000;

    public void setFeedback(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("The rating must be between 1 and 5");
        }
        if (comment != null && comment.strip().length() > MAX_FEEDBACK_LENGTH) {
            throw new IllegalArgumentException("The comment is too long (" + MAX_FEEDBACK_LENGTH + " characters max)");
        }
        this.feedbackRating = rating;
        this.feedbackComment = comment == null || comment.isBlank() ? null : comment.strip();
        this.feedbackTime = Instant.now();
    }

    // will come (or came): attending, or checked in by an admin
    public Boolean getMorning() {
        return morning;
    }

    public Boolean getAfternoon() {
        return afternoon;
    }

    // the answer of the volunteer: coming in the morning and/or the afternoon, or not coming (both false)
    public void setPeriods(boolean morning, boolean afternoon) {
        this.morning = morning;
        this.afternoon = afternoon;
        this.attending = morning || afternoon;
    }

    // will come (or came) for this period: a period not said counts (an older answer, or a check-in)
    public boolean isComingFor(boolean morningPeriod) {
        var period = morningPeriod ? morning : afternoon;
        return isComing() && !Boolean.FALSE.equals(period);
    }

    public boolean isComing() {
        return Boolean.TRUE.equals(attending) || checkInTime != null;
    }

    public boolean hasFeedback() {
        return feedbackRating != null;
    }

    public Instant getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Instant updateTime) {
        this.updateTime = updateTime;
    }
}
