// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.Utils.*;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Optional;
import org.montrealjug.billetterie.entity.*;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.security.SecurityConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class CheckInController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CheckInController.class.getName());

    private final BookerRepository bookerRepository;
    private final EventRepository eventRepository;
    private final ActivityRepository activityRepository;

    public CheckInController(
        BookerRepository bookerRepository,
        EventRepository eventRepository,
        ActivityRepository activityRepository
    ) {
        this.bookerRepository = bookerRepository;
        this.eventRepository = eventRepository;
        this.activityRepository = activityRepository;
    }

    public record CheckInRequest(@NotNull Long activityId, @NotNull Long participantId, boolean checked) {}

    @GetMapping("/admin/bookings/{signature}")
    public String startCheckIn(@PathVariable String signature, Model model) {
        Optional<Booker> optionalBooker = bookerRepository.findByEmailSignature(signature);
        Optional<Event> optionalEvent = eventRepository.findByActiveIsTrue();

        // we found the Booker, and there is an active Event, so admin can check in participants
        if (optionalBooker.isPresent() && optionalEvent.isPresent()) {
            var booker = optionalBooker.get();
            var bookerParticipants = booker.getParticipants();
            var event = optionalEvent.get();
            // Create presentation event
            PresentationEvent presentationEvent = new PresentationEvent(
                event.getId(),
                event.getTitle(),
                markdownToHtml(event.getDescription()),
                event.getDate(),
                toPresentationActivitiesLimitedToBooker(event.getActivities(), bookerParticipants),
                event.isActive(),
                event.getImagePath(),
                event.getLocation()
            );

            // Add attributes to model
            model.addAttribute("event", presentationEvent);
            model.addAttribute("booker", booker);

            // Return checkin template
            return "checkin";
        } else {
            throw new org.montrealjug.billetterie.exception.EntityNotFoundException("Booker or Event not found");
        }
    }

    @PutMapping("/admin/bookings/checkin")
    public ResponseEntity<?> checkInParticipant(@RequestBody CheckInRequest checkInRequest) {
        return checkIn(checkInRequest, false);
    }

    // the check-in volunteers (and above) from the volunteer space: only the children of the active event, the one
    // they see (the role is checked by `SecurityConfiguration`)
    @PutMapping(SecurityConfiguration.VOLUNTEER_SPACE_CHECKIN)
    public ResponseEntity<?> checkInFromVolunteerSpace(@RequestBody CheckInRequest checkInRequest) {
        return checkIn(checkInRequest, true);
    }

    private ResponseEntity<?> checkIn(CheckInRequest checkInRequest, boolean activeEventOnly) {
        try {
            Activity activity = activityRepository
                .findById(checkInRequest.activityId())
                .filter(found -> !activeEventOnly || found.getEvent().isActive())
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));

            // Find the participant in the activity
            ActivityParticipant activityParticipant = activity
                .getParticipants()
                .stream()
                .filter(ap -> ap.getParticipant().getId() == checkInRequest.participantId())
                .findFirst()
                .orElseGet(() ->
                    activity
                        .getWaitingParticipants()
                        .stream()
                        .filter(ap -> ap.getParticipant().getId() == checkInRequest.participantId())
                        .findFirst()
                        .orElseThrow(() -> new EntityNotFoundException("Participant not found in this activity"))
                );

            // Update check-in time based on the checked status
            if (checkInRequest.checked()) {
                activityParticipant.setCheckInTime(Instant.now());
            } else {
                activityParticipant.setCheckInTime(null);
            }

            // Save the updated activity
            activityRepository.save(activity);

            // Return success response
            if (checkInRequest.checked()) {
                return ResponseEntity.ok().body("{\"message\":\"Participant successfully checked in\"}");
            } else {
                return ResponseEntity.ok().body("{\"message\":\"Participant successfully UNchecked\"}");
            }
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("{\"message\":\"" + e.getMessage() + "\"}");
        } catch (Exception e) {
            LOGGER.error("Error checking in participant: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                "{\"message\":\"An error occurred while checking in the participant\"}"
            );
        }
    }
}
