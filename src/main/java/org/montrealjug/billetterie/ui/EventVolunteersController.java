// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.RegistrationController.retrieveBaseUrl;
import static org.montrealjug.billetterie.ui.Utils.isBlank;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerParticipation;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

// how the volunteers of an event are spread among its workshops, and their feedback
@Controller
@RequestMapping("/admin/events/{eventId}")
public class EventVolunteersController {

    private final VolunteerService volunteerService;
    private final EmailService emailService;

    public EventVolunteersController(VolunteerService volunteerService, EmailService emailService) {
        this.volunteerService = volunteerService;
        this.emailService = emailService;
    }

    /**
     * The volunteers of a workshop: the ones coming (or checked in) whose workshop type is the workshop's one;
     * a volunteer helps the workshops of their type in the morning and in the afternoon.
     */
    public record WorkshopStaffing(Activity activity, WorkshopType type, List<Volunteer> volunteers, int minimum) {
        public int missing() {
            return Math.max(0, minimum - volunteers.size());
        }

        public boolean isStaffed() {
            return volunteers.size() >= minimum;
        }
    }

    // `workshop`: the workshop the volunteer helped (of this event, else their default one); null if unknown
    public record Feedback(Volunteer volunteer, WorkshopType workshop, int rating, String comment) {}

    @GetMapping("/volunteers")
    @Transactional(readOnly = true)
    public String volunteers(@PathVariable long eventId, Model model) {
        addWorkshopsModel(event(eventId), model);
        return "event-volunteers";
    }

    // the volunteers of each workshop and their feedback: for the admins, and read only in the volunteer space
    void addWorkshopsModel(Event event, Model model) {
        var participations = volunteerService.participations(event);
        var coming = participations.stream().filter(VolunteerParticipation::isComing).toList();
        var staffings = event
            .getActivities()
            .stream()
            .sorted(Comparator.comparing(Activity::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
            .map(activity -> staffing(activity, coming))
            .toList();
        var withoutWorkshop = coming
            .stream()
            .filter(p -> p.getEffectiveWorkshopType() == null)
            .map(VolunteerParticipation::getVolunteer)
            .sorted(Comparator.comparing(Volunteer::getFullName, String.CASE_INSENSITIVE_ORDER))
            .toList();
        var feedbacks = participations
            .stream()
            .filter(VolunteerParticipation::hasFeedback)
            .map(p ->
                new Feedback(
                    p.getVolunteer(),
                    p.getEffectiveWorkshopType(),
                    p.getFeedbackRating(),
                    p.getFeedbackComment()
                )
            )
            .toList();
        OptionalDouble averageRating = feedbacks.stream().mapToInt(Feedback::rating).average();

        model.addAttribute("event", event);
        model.addAttribute("staffings", staffings);
        model.addAttribute("withoutWorkshop", withoutWorkshop);
        // the workshop of each volunteer coming, for this event: an admin can move them without changing their default
        model.addAttribute(
            "assignments",
            coming
                .stream()
                .sorted(
                    Comparator.comparing(
                        (VolunteerParticipation p) -> p.getVolunteer().getFullName(),
                        String.CASE_INSENSITIVE_ORDER
                    )
                )
                .toList()
        );
        model.addAttribute(
            "movedIds",
            coming
                .stream()
                .filter(
                    p -> p.getWorkshopType() != null && p.getWorkshopType() != p.getVolunteer().getDefaultWorkshopType()
                )
                .map(p -> p.getVolunteer().getId())
                .collect(Collectors.toSet())
        );
        model.addAttribute("comingCount", coming.size());
        model.addAttribute(
            "noAnswerCount",
            volunteerService.volunteers().size() -
                participations
                    .stream()
                    .filter(p -> p.getAttending() != null || p.getCheckInTime() != null)
                    .count()
        );
        model.addAttribute("feedbacks", feedbacks);
        model.addAttribute(
            "averageRating",
            averageRating.isPresent() ? "%.1f".formatted(averageRating.getAsDouble()) : null
        );
    }

    // null: back to the volunteer's default workshop
    public record WorkshopRequest(WorkshopType workshopType) {}

    // moves a volunteer to another workshop for this event only: their default workshop does not change
    @PutMapping("/volunteers/{volunteerId}/workshop")
    @ResponseBody
    public ResponseEntity<?> workshop(
        @PathVariable long eventId,
        @PathVariable long volunteerId,
        @RequestBody WorkshopRequest workshopRequest
    ) {
        var participation = volunteerService.setWorkshop(event(eventId), volunteerId, workshopRequest.workshopType());
        var workshop = participation.getEffectiveWorkshopType();
        return ResponseEntity.ok(Map.of("workshop", workshop == null ? "" : workshop.label()));
    }

    public record FeedbackEmailRequest(String subject, String body, Boolean throttled) {}

    // asks the volunteers of the event for their feedback: their email links to the feedback form
    @PostMapping("/send-volunteer-feedback")
    @ResponseBody
    @Transactional(readOnly = true)
    public ResponseEntity<?> sendFeedbackEmail(
        @PathVariable long eventId,
        @RequestBody FeedbackEmailRequest feedbackEmailRequest,
        HttpServletRequest request
    ) {
        if (isBlank(feedbackEmailRequest.subject()) || isBlank(feedbackEmailRequest.body())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subject and message are required"));
        }
        var event = event(eventId);
        var baseUrl = retrieveBaseUrl(request);
        List<Email> emails = volunteerService
            .feedbackRecipients(event)
            .stream()
            .map(volunteer ->
                Email.volunteerMessage(
                    EmailType.VOLUNTEER_FEEDBACK,
                    volunteer,
                    event,
                    feedbackEmailRequest.subject(),
                    feedbackEmailRequest.body(),
                    baseUrl
                )
            )
            .toList();
        emailService.sendEmails(emails, null, Boolean.TRUE.equals(feedbackEmailRequest.throttled()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("count", emails.size()));
    }

    static WorkshopStaffing staffing(Activity activity, List<VolunteerParticipation> coming) {
        var type = activity.getEffectiveWorkshopType().orElse(null);
        // the volunteers coming for the period of the workshop (morning, else afternoon)
        var morning = activity.getStartTime() == null || activity.getStartTime().toLocalTime().isBefore(LocalTime.NOON);
        var volunteers =
            type == null
                ? List.<Volunteer>of()
                : coming
                      .stream()
                      .filter(p -> p.getEffectiveWorkshopType() == type)
                      .filter(p -> p.isComingFor(morning))
                      .map(VolunteerParticipation::getVolunteer)
                      .sorted(Comparator.comparing(Volunteer::getFullName, String.CASE_INSENSITIVE_ORDER))
                      .toList();
        return new WorkshopStaffing(activity, type, volunteers, activity.getEffectiveMinVolunteers());
    }

    private Event event(long eventId) {
        return volunteerService.event(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
    }
}
