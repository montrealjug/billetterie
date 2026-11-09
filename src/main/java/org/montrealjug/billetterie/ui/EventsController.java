// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.Utils.*;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.email.EmailModel.EmailType;
import org.montrealjug.billetterie.email.EmailTemplateService;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Booker;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.exception.RedirectableNotFoundException;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.service.BookerFeedbackService;
import org.montrealjug.billetterie.service.DefaultWorkshopService;
import org.montrealjug.billetterie.service.ParticipantNoteService;
import org.montrealjug.billetterie.service.VolunteerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin/events")
public class EventsController {

    private final EventRepository eventRepository;
    private final ActivityRepository activityRepository;
    private final EmailTemplateService emailTemplateService;
    private final ParticipantNoteService participantNoteService;
    private final VolunteerService volunteerService;
    private final BookerRepository bookerRepository;
    private final BookerFeedbackService bookerFeedbackService;
    private final DefaultWorkshopService defaultWorkshopService;

    public EventsController(
        EventRepository eventRepository,
        ActivityRepository activityRepository,
        EmailTemplateService emailTemplateService,
        ParticipantNoteService participantNoteService,
        VolunteerService volunteerService,
        BookerRepository bookerRepository,
        BookerFeedbackService bookerFeedbackService,
        DefaultWorkshopService defaultWorkshopService
    ) {
        this.defaultWorkshopService = defaultWorkshopService;
        this.bookerRepository = bookerRepository;
        this.bookerFeedbackService = bookerFeedbackService;
        this.eventRepository = eventRepository;
        this.activityRepository = activityRepository;
        this.emailTemplateService = emailTemplateService;
        this.participantNoteService = participantNoteService;
        this.volunteerService = volunteerService;
    }

    @GetMapping("")
    public String events(Model model) {
        var events = this.eventRepository.findAllByOrderByDateDescIdDesc();
        model.addAttribute("events", events.stream().map(Utils::toPresentationEvent).toList());
        // volunteers' notes on the children (⚠️ for the open alerts) of each event, and the blacklisted bookers (⚫)
        model.addAttribute("noteSummaries", participantNoteService.summariesByEventAndParticipant(events));
        model.addAttribute("blacklistedEmails", blacklistedEmails());
        model.addAttribute("feedbackTexts", emailTemplateService.effective(EmailType.VOLUNTEER_FEEDBACK));
        model.addAttribute("feedbackRecipients", volunteerService.feedbackRecipientCounts(events));
        // the parents of the children who came are asked for their feedback too; their answers, under each event
        model.addAttribute("parentsFeedbackTexts", emailTemplateService.effective(EmailType.BOOKER_FEEDBACK));
        model.addAttribute("attendanceTexts", emailTemplateService.effective(EmailType.BOOKER_ATTENDANCE));
        model.addAttribute("parentsFeedbacks", bookerFeedbackService.feedbacksByEvent(events));
        // default messages of the "contact" buttons; each event's values are filled in by the template
        model.addAttribute("participantsTexts", emailTemplateService.effective(EmailType.BOOKER_PARTICIPANTS));
        model.addAttribute("waitingListTexts", emailTemplateService.effective(EmailType.BOOKER_WAITING_LIST));
        return "events-list";
    }

    private java.util.Set<String> blacklistedEmails() {
        return bookerRepository.findByBlacklistedTrue().stream().map(Booker::getEmail).collect(Collectors.toSet());
    }

    @PostMapping
    public ResponseEntity<Void> createEvents(
        @Valid PresentationEvent event,
        // the French and English tabs of the description (else the `description` of the event)
        @RequestParam(required = false) String descriptionFr,
        @RequestParam(required = false) String descriptionEn,
        // the box « Add the default workshops » of the form (absent: unchecked)
        @RequestParam(required = false) Boolean withDefaultWorkshops
    ) {
        Event entity = new Event();
        entity.setDescription(description(event, descriptionFr, descriptionEn));
        entity.setTitle(event.title());
        entity.setDate(event.date());
        entity.setLocation(event.location());
        entity = eventRepository.save(entity);
        if (Boolean.TRUE.equals(withDefaultWorkshops)) {
            defaultWorkshopService.addTo(entity);
        }

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/events")).build();
    }

    @GetMapping("{id}")
    public String event(Model model, @PathVariable long id) {
        Optional<Event> optionalEvent = this.eventRepository.findById(id);
        PresentationEvent presentationEvent;
        if (optionalEvent.isPresent()) {
            Event event = optionalEvent.get();
            presentationEvent = new PresentationEvent(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getDate(),
                Collections.emptyList(),
                event.isActive(),
                event.getImagePath(),
                event.getLocation()
            );
        } else {
            throw new EntityNotFoundException("Event with id " + id + " not found", "events-create-update");
        }
        model.addAttribute("event", presentationEvent);
        return "events-create-update";
    }

    @PostMapping("{id}")
    public ResponseEntity<Void> updateEvent(
        @Valid PresentationEvent presentationEvent,
        @PathVariable long id,
        @RequestParam(required = false) String descriptionFr,
        @RequestParam(required = false) String descriptionEn
    ) {
        Optional<Event> optionalEvent = this.eventRepository.findById(id);

        if (optionalEvent.isPresent()) {
            Event event = optionalEvent.get();
            event.setTitle(presentationEvent.title());
            event.setDescription(description(presentationEvent, descriptionFr, descriptionEn));
            event.setDate(presentationEvent.date());
            event.setLocation(presentationEvent.location());
            event.setActive(presentationEvent.active() != null ? presentationEvent.active() : false);
            eventRepository.save(event);
        } else {
            throw new RedirectableNotFoundException("Event with id " + id + " not found", "/admin/events/" + id);
        }

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/events")).build();
    }

    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        Optional<Event> optionalEvent = this.eventRepository.findById(id);
        if (optionalEvent.isPresent()) {
            this.eventRepository.deleteById(id);

            return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
        } else {
            throw new RedirectableNotFoundException("Event with id " + id + " not found", "/admin/events/" + id);
        }
    }

    @GetMapping("createEvent")
    public String createEvent(Model model) {
        model.addAttribute("defaultWorkshops", defaultWorkshopService.defaults().size());
        return "events-create-update";
    }

    @GetMapping("{id}/createActivity")
    public String createActivity(Model model, @PathVariable final Long id) {
        Optional<Event> optionalEvent = this.eventRepository.findById(id);

        if (optionalEvent.isEmpty()) {
            throw new EntityNotFoundException("Event with id " + id + " not found", "activities-create-update");
        }
        model.addAttribute("eventId", id);
        return "activities-create-update";
    }

    @GetMapping("{eventId}/activities/{activityId}")
    public String activity(Model model, @PathVariable long eventId, @PathVariable Long activityId) {
        Optional<Activity> optionalActivity = this.activityRepository.findById(activityId);
        PresentationActivity presentationActivity;
        if (optionalActivity.isPresent()) {
            Activity activity = optionalActivity.get();
            presentationActivity = toPresentationActivity(activity, false);
        } else {
            throw new EntityNotFoundException(
                "Activity with id " + activityId + " not found",
                "activities-create-update"
            );
        }
        model.addAttribute("activity", presentationActivity);
        model.addAttribute("workshopType", optionalActivity.get().getWorkshopType());
        model.addAttribute("minVolunteers", optionalActivity.get().getMinVolunteers());
        model.addAttribute("imageUrl", optionalActivity.get().getImageUrl());
        model.addAttribute("eventId", eventId);
        return "activities-create-update";
    }

    @PostMapping("{eventId}/activities/{activityId}")
    public ResponseEntity<Void> updateActivity(
        @Valid PresentationActivity presentationActivity,
        @PathVariable long eventId,
        @PathVariable long activityId,
        @RequestParam(required = false) WorkshopType workshopType,
        @RequestParam(required = false) Integer minVolunteers,
        @RequestParam(required = false) String imageUrl
    ) {
        Optional<Activity> optionalActivity = activityRepository.findById(activityId);

        if (optionalActivity.isPresent()) {
            Activity activity = optionalActivity.get();

            activity.setTitle(presentationActivity.title());
            activity.setDescription(presentationActivity.description());
            activity.setMaxParticipants(presentationActivity.maxParticipants());
            activity.setMaxWaitingQueue(presentationActivity.maxWaitingQueue());
            applyVolunteersNeeds(activity, workshopType, minVolunteers);
            activity.setImageUrl(validImageUrl(imageUrl));

            eventRepository.findById(eventId).ifPresent(event -> {
                LocalDate date = event.getDate();
                LocalDateTime localDateTime = date.atTime(presentationActivity.time());
                activity.setStartTime(localDateTime);
            });

            activityRepository.save(activity);
        } else {
            throw new RedirectableNotFoundException(
                "Activity with id " + activityId + " not found",
                eventId + "/activities/" + activityId
            );
        }

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/events")).build();
    }

    @PostMapping("{id}/activities")
    public ResponseEntity<Void> saveActivity(
        @Valid PresentationActivity activity,
        @PathVariable long id,
        @RequestParam(required = false) WorkshopType workshopType,
        @RequestParam(required = false) Integer minVolunteers,
        @RequestParam(required = false) String imageUrl
    ) {
        var validImageUrl = validImageUrl(imageUrl);
        Optional<Event> byId = eventRepository.findById(id);

        byId.ifPresentOrElse(
            event -> {
                Activity entity = new Activity();
                entity.setDescription(activity.description());
                entity.setTitle(activity.title());
                entity.setMaxParticipants(activity.maxParticipants());
                entity.setMaxWaitingQueue(activity.maxWaitingQueue());
                applyVolunteersNeeds(entity, workshopType, minVolunteers);
                entity.setImageUrl(validImageUrl);
                entity.setEvent(event);

                LocalDate date = event.getDate();
                LocalDateTime localDateTime = date.atTime(activity.time());

                entity.setStartTime(localDateTime);
                event.getActivities().add(entity);
                eventRepository.save(event);
            },
            () -> {
                throw new EntityNotFoundException("Event with id " + id + " not found", "activities-create-update");
            }
        );
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin/events")).build();
    }

    // the description from the French and English tabs of the form, else the one field `description`
    private static String description(PresentationEvent event, String descriptionFr, String descriptionEn) {
        if (descriptionFr == null && descriptionEn == null) {
            return event.description();
        }
        if (descriptionFr == null || descriptionFr.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The French description is required");
        }
        return Utils.eventDescription(descriptionFr, descriptionEn);
    }

    // an https address, else a bad request with its reason
    private static String validImageUrl(String imageUrl) {
        try {
            return DefaultWorkshopService.imageUrl(imageUrl);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    // the kind of workshop and the minimum number of volunteers it needs (null: the default of the kind)
    private static void applyVolunteersNeeds(Activity activity, WorkshopType workshopType, Integer minVolunteers) {
        if (minVolunteers != null && minVolunteers < 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The minimum number of volunteers can't be negative"
            );
        }
        activity.setWorkshopType(workshopType);
        activity.setMinVolunteers(minVolunteers);
    }

    @DeleteMapping("{eventId}/activities/{activityId}")
    public ResponseEntity<Void> deleteActivity(@PathVariable long eventId, @PathVariable long activityId) {
        this.eventRepository.findById(eventId).ifPresent(event -> {
            Optional<Activity> optionalActivity = activityRepository.findById(activityId);
            optionalActivity.ifPresent(activity -> {
                event.getActivities().remove(activity);
                eventRepository.save(event);
                activityRepository.delete(activity);
            });
        });
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("{eventId}/status")
    public String eventStatus(Model model, @PathVariable long eventId) {
        Optional<Event> optionalEvent = this.eventRepository.findById(eventId);

        if (optionalEvent.isEmpty()) {
            throw new RedirectableNotFoundException("Event with id " + eventId + " not found", "/admin/events");
        }

        Event event = optionalEvent.get();
        PresentationEvent presentationEvent = new PresentationEvent(
            event.getId(),
            event.getTitle(),
            markdownToHtml(event.getDescription()),
            event.getDate(),
            toPresentationActivities(event.getActivities()),
            event.isActive(),
            event.getImagePath(),
            event.getLocation()
        );

        model.addAttribute("event", presentationEvent);
        return "event-status";
    }
}
