// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.montrealjug.billetterie.ui.Utils.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.montrealjug.billetterie.email.EmailModel.Email;
import org.montrealjug.billetterie.email.EmailService;
import org.montrealjug.billetterie.entity.*;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.ActivityParticipantRepository;
import org.montrealjug.billetterie.repository.ActivityRepository;
import org.montrealjug.billetterie.repository.BookerRepository;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.ParticipantRepository;
import org.montrealjug.billetterie.service.QrCodeService;
import org.montrealjug.billetterie.service.SignatureService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class RegistrationController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RegistrationController.class.getName());

    private final BookerRepository bookerRepository;
    private final SignatureService signatureService;
    private final QrCodeService qrCodeService;
    private final EmailService emailService;
    private final EventRepository eventRepository;
    private final ActivityRepository activityRepository;
    private final ActivityParticipantRepository activityParticipantRepository;
    private final ParticipantRepository participantRepository;

    public RegistrationController(
        BookerRepository bookerRepository,
        SignatureService signatureService,
        QrCodeService qrCodeService,
        EmailService emailService,
        EventRepository eventRepository,
        ActivityRepository activityRepository,
        ActivityParticipantRepository activityParticipantRepository,
        ParticipantRepository participantRepository
    ) {
        this.bookerRepository = bookerRepository;
        this.signatureService = signatureService;
        this.qrCodeService = qrCodeService;
        this.emailService = emailService;
        this.eventRepository = eventRepository;
        this.activityRepository = activityRepository;
        this.activityParticipantRepository = activityParticipantRepository;
        this.participantRepository = participantRepository;
    }

    public record BookerCheck(@NotBlank String email) {}

    @PostMapping("/check-returning-booker")
    public ResponseEntity<?> checkReturningBooker(
        @RequestBody @Valid BookerCheck bookerCheck,
        HttpServletRequest request
    ) {
        return bookerRepository
            .findById(bookerCheck.email().toLowerCase().trim())
            .map(booker -> {
                if (booker.isBlacklisted()) {
                    // no link: they can't register anymore (same answer as for the others)
                    return ResponseEntity.noContent().build();
                }
                var baseUrl = retrieveBaseUrl(request);
                // someone is trying to use a known but not confirmed email
                // send the email for confirmation again
                if (booker.getValidationTime() == null) {
                    emailService.sendEmail(Email.afterRegistration(booker, baseUrl));
                } else {
                    // send the email for returning Booker otherwise
                    emailService.sendEmail(Email.returningBooker(booker, baseUrl));
                }
                return ResponseEntity.noContent().build();
            })
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/register-booker")
    public ResponseEntity<?> registerBooker(@RequestBody @Valid PresentationBooker booker, HttpServletRequest request)
        throws Exception {
        String email = booker.email().toLowerCase();

        // Check if email already exists in the database
        if (bookerRepository.existsById(email)) {
            // should never happen as it should be tested first via `/check-returning-booker`
            // but let's play it safe if someone tries to call this directly without using our UI
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                "{\"message\":\"Email address already registered\"}"
            );
        }

        // Generate a signature for the booker using the email
        var signature = signatureService.signAndTrim(email);

        var bookerEntity = new Booker();
        bookerEntity.setFirstName(booker.firstName());
        bookerEntity.setLastName(booker.lastName());
        bookerEntity.setEmail(email);
        bookerEntity.setEmailSignature(signature);
        bookerRepository.save(bookerEntity);

        var baseUrl = retrieveBaseUrl(request);
        emailService.sendEmail(Email.afterRegistration(bookerEntity, baseUrl));

        return ResponseEntity.status(HttpStatus.CREATED).body(signature);
    }

    public record ParticipantSubmission(
        @NotBlank String firstName,
        @NotBlank String lastName,
        // checked by `registerParticipants`: a child (see `MAX_AGE`)
        int yearOfBirth,
        @NotNull Long activityId,
        @NotBlank String bookerEmailSignature
    ) {
        // the signature is the booker's access token: never log it
        @Override
        public String toString() {
            return "ParticipantSubmission[firstName=%s, lastName=%s, yearOfBirth=%d, activityId=%d]".formatted(
                firstName,
                lastName,
                yearOfBirth,
                activityId
            );
        }
    }

    // a booker blacklisted by an admin can't register children anymore
    private static ResponseEntity<String> registrationRefused() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            "{\"message\":\"Registration is not possible, please contact Devoxx4Kids Québec\"}"
        );
    }

    static boolean isAlreadyRegistered(Activity activity, Participant participant) {
        return activity
            .getParticipants()
            .stream()
            .anyMatch(activityParticipant -> activityParticipant.getParticipant().getId() == participant.getId());
    }

    @PostMapping("/events/{eventId}/registerParticipant")
    public ResponseEntity<?> registerParticipant(
        @PathVariable Long eventId,
        @RequestBody @Valid ParticipantSubmission participantSub
    ) {
        // Log the participant information
        LOGGER.info("Received participant registration for event " + eventId + ": " + participantSub);

        try {
            // Check if the activityId matches an existing activity
            Activity activity = activityRepository
                .findById(participantSub.activityId())
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));

            // Check if the emailSignature matches an existing booker
            Booker booker = bookerRepository
                .findByEmailSignature(participantSub.bookerEmailSignature())
                .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
            if (booker.isBlacklisted()) {
                return registrationRefused();
            }
            var refusal = refusal(eventId, booker, List.of(participantSub));
            if (refusal != null) {
                return ResponseEntity.badRequest().body(Map.of("message", refusal));
            }

            Participant participant = booker
                .getParticipants()
                .stream()
                .filter(p -> isSameParticipant(p, participantSub))
                .findFirst()
                .orElseGet(() -> {
                    // Create and save the participant entity
                    Participant participantToCreate = new Participant();
                    participantToCreate.setFirstName(participantSub.firstName());
                    participantToCreate.setLastName(participantSub.lastName());
                    participantToCreate.setYearOfBirth(participantSub.yearOfBirth());
                    participantToCreate.setBooker(booker);
                    return participantRepository.save(participantToCreate);
                });

            // registering twice the same participant is a no-op (double submit, stale page, etc.)
            if (isAlreadyRegistered(activity, participant)) {
                LOGGER.info("Participant already registered, ignoring: {}", participantSub);
                return ResponseEntity.ok().body(participantSub);
            }

            // Check if both regular spots and waiting queue are full
            if (activity.getRegistrationStatus().equals(Activity.RegistrationStatus.CLOSED)) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    "{\"message\":\"This activity is full and the waiting queue is also" + " full\"}"
                );
            }

            // Create and save the ActivityParticipant entity
            ActivityParticipant activityParticipant = new ActivityParticipant();
            activityParticipant.setActivity(activity);
            activityParticipant.setParticipant(participant);
            activityParticipant.getActivityParticipantKey().setActivityId(activity.getId());
            activityParticipant.getActivityParticipantKey().setParticipantId(participant.getId());

            activity.getParticipants().add(activityParticipant);

            activityRepository.save(activity);

            // Return a success response with the participant data for display
            return ResponseEntity.ok().body(participantSub);
        } catch (DataIntegrityViolationException e) {
            LOGGER.warn("Data integrity violation: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                "{\"message\":\"Failed to register participant due to data integrity" + " violation\"}"
            );
        } catch (Exception e) {
            LOGGER.error("Error registering participant: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                "{\"message\":\"An error occurred while registering the participant\"}"
            );
        }
    }

    // the oldest child a parent can register, in years
    public static final int MAX_AGE = 18;

    // a field left empty: a message for the parent, not the technical one of the validation
    @ExceptionHandler(org.springframework.web.method.annotation.HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, String>> invalidSubmission() {
        return ResponseEntity.badRequest().body(Map.of("message", I18n.t("form.allFields")));
    }

    @PostMapping("/events/{eventId}/registerParticipants")
    public ResponseEntity<?> registerParticipants(
        @PathVariable Long eventId,
        @RequestBody List<@Valid ParticipantSubmission> participantSubs,
        HttpServletRequest request
    ) {
        // Log the batch registration request
        LOGGER.info(
            "Received batch participant registration for event {}: {} participants",
            eventId,
            participantSubs.size()
        );

        if (participantSubs.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("{\"message\":\"No participants provided\"}");
        }
        // a child: born in the last MAX_AGE years (the page has the same limits)
        var thisYear = java.time.LocalDate.now(Event.ZONE).getYear();
        if (
            participantSubs.stream().anyMatch(p -> p.yearOfBirth() < thisYear - MAX_AGE || p.yearOfBirth() > thisYear)
        ) {
            return ResponseEntity.badRequest().body(
                Map.of(
                    "message",
                    I18n.t("form.yearOfBirth", String.valueOf(thisYear - MAX_AGE), String.valueOf(thisYear))
                )
            );
        }

        Booker booker = bookerRepository
            .findByEmailSignature(participantSubs.getFirst().bookerEmailSignature())
            .orElseThrow(() -> new EntityNotFoundException("Booker not found"));
        if (booker.isBlacklisted()) {
            return registrationRefused();
        }

        Event event = eventRepository
            .findById(eventId)
            .orElseThrow(() -> new EntityNotFoundException("Event not found"));
        // nothing saved when one child can not be registered
        var refusal = refusal(eventId, booker, participantSubs);
        if (refusal != null) {
            return ResponseEntity.badRequest().body(Map.of("message", refusal));
        }
        try {
            // Process each participant
            for (ParticipantSubmission participantSub : participantSubs) {
                // Check if the activityId matches an existing activity
                Activity activity = activityRepository
                    .findById(participantSub.activityId())
                    .orElseThrow(() ->
                        new EntityNotFoundException("Activity not found: " + participantSub.activityId())
                    );

                // Check if both regular spots and waiting queue are full
                if (activity.getRegistrationStatus().equals(Activity.RegistrationStatus.CLOSED)) {
                    // Skip this participant if the activity is full
                    LOGGER.warn(
                        "Activity {} is full, skipping participant: {} {}",
                        activity.getId(),
                        participantSub.firstName(),
                        participantSub.lastName()
                    );
                    continue;
                }

                Participant participant = booker
                    .getParticipants()
                    .stream()
                    .filter(p -> isSameParticipant(p, participantSub))
                    .findFirst()
                    .orElseGet(() -> {
                        // Create and save the participant entity
                        Participant participantToCreate = new Participant();
                        participantToCreate.setFirstName(participantSub.firstName());
                        participantToCreate.setLastName(participantSub.lastName());
                        participantToCreate.setYearOfBirth(participantSub.yearOfBirth());
                        participantToCreate.setBooker(booker);
                        return participantRepository.save(participantToCreate);
                    });

                // registering twice the same participant is a no-op (double submit, stale page, etc.)
                if (isAlreadyRegistered(activity, participant)) {
                    LOGGER.info("Participant already registered, skipping: {}", participantSub);
                    continue;
                }

                // Create and save the ActivityParticipant entity
                ActivityParticipant activityParticipant = new ActivityParticipant();
                activityParticipant.setActivity(activity);
                activityParticipant.setParticipant(participant);
                activityParticipant.getActivityParticipantKey().setActivityId(activity.getId());
                activityParticipant.getActivityParticipantKey().setParticipantId(participant.getId());

                activity.getParticipants().add(activityParticipant);
                activityRepository.save(activity);
            }

            var participantsForEventAndBooker =
                activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                    eventId,
                    booker.getEmail()
                );
            emailService.sendEmail(
                Email.afterParticipantsChanges(
                    booker,
                    toPresentationActivityParticipants(participantsForEventAndBooker),
                    event,
                    retrieveBaseUrl(request),
                    qrCodeService.generateQrCode(
                        retrieveBaseUrl(request) + "/admin/bookings/" + booker.getEmailSignature()
                    )
                )
            );

            // Return a success response
            return ResponseEntity.ok().body("{\"message\":\"All participants registered successfully\"}");
        } catch (DataIntegrityViolationException e) {
            LOGGER.warn("Data integrity violation: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                "{\"message\":\"Failed to register participants due to data integrity violation\"}"
            );
        } catch (Exception e) {
            LOGGER.error("Error registering participants: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                "{\"message\":\"An error occurred while registering the participants\"}"
            );
        }
    }

    @DeleteMapping("/events/{eventId}/removeParticipant")
    public ResponseEntity<?> removeParticipant(
        @PathVariable Long eventId,
        @RequestBody @Valid ParticipantSubmission participantSub,
        HttpServletRequest request
    ) {
        // Log the participant information
        LOGGER.info("Received participant removal request {}: {}", eventId, participantSub);

        try {
            // Check if the activityId matches an existing activity
            Activity activity = activityRepository
                .findById(participantSub.activityId())
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));

            var lastParticipantBeforeRemoval = activity
                .getNonWaitingParticipants()
                .stream()
                .toList()
                .getLast()
                .getParticipant();

            // Check if the emailSignature matches an existing booker
            Booker booker = bookerRepository
                .findByEmailSignature(participantSub.bookerEmailSignature())
                .orElseThrow(() -> new EntityNotFoundException("Booker not found"));

            Event event = eventRepository
                .findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event not found"));

            var participantToRemove = booker
                .getParticipants()
                .stream()
                .filter(p -> isSameParticipant(p, participantSub))
                .findFirst();
            if (participantToRemove.isEmpty()) {
                LOGGER.info("Participant to remove not found: {}", participantSub);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Participant not found\"}");
            }
            Participant participant = participantToRemove.get();

            //            Set<ActivityParticipant> activityParticipantSet = activity.getParticipants().stream().filter(activityParticipant ->
            //                    !(activityParticipant.getParticipant().getId() == participant.getId())
            //            ).collect(Collectors.toSet());

            ActivityParticipant activityParticipantToRemove = activity
                .getParticipants()
                .stream()
                .filter(activityParticipant -> activityParticipant.getParticipant().getId() == participant.getId())
                .findFirst()
                .orElseThrow();

            activity.getParticipants().remove(activityParticipantToRemove);
            //            activity.setParticipants(activityParticipantSet);
            activityRepository.save(activity);

            List<ActivityParticipant> allActivityParticipantByEventIdAndBookerEmail =
                activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
                    eventId,
                    booker.getEmail()
                );

            emailService.sendEmail(
                Email.afterParticipantsChanges(
                    booker,
                    toPresentationActivityParticipants(allActivityParticipantByEventIdAndBookerEmail),
                    event,
                    retrieveBaseUrl(request),
                    qrCodeService.generateQrCode(
                        retrieveBaseUrl(request) + "/admin/bookings/" + booker.getEmailSignature()
                    )
                )
            );

            activity = activityRepository
                .findById(participantSub.activityId())
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));

            var lastParticipantAfterRemoval = activity
                .getNonWaitingParticipants()
                .stream()
                .toList()
                .getLast()
                .getParticipant();

            if (!lastParticipantBeforeRemoval.equals(lastParticipantAfterRemoval)) {
                // this participant just got upgraded from waiting to non-waiting
                ActivityParticipant upgradedActivityParticipant = activity.getNonWaitingParticipants().getLast();
                Booker upgradedParticipantBooker = lastParticipantAfterRemoval.getBooker();
                emailService.sendEmail(
                    Email.participantUpgraded(
                        upgradedParticipantBooker,
                        toPresentationParticipantActivity(upgradedActivityParticipant),
                        event,
                        retrieveBaseUrl(request),
                        qrCodeService.generateQrCode(
                            retrieveBaseUrl(request) +
                                "/admin/bookings/" +
                                upgradedParticipantBooker.getEmailSignature()
                        )
                    )
                );
            }

            // Return a success response with the participant data for display
            // Not really necessary as the UI gets updated by reloading the page, but leaving here just in case
            return ResponseEntity.ok().body(participantSub);
        } catch (DataIntegrityViolationException e) {
            LOGGER.warn("Data integrity violation: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                "{\"message\":\"Failed to remove participant due to data integrity" + " violation\"}"
            );
        } catch (NoSuchElementException e) {
            LOGGER.info("UI tried to remove non existant participant");
            return ResponseEntity.ok().body(participantSub);
        } catch (Exception e) {
            LOGGER.error("Error removing participant: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                "{\"message\":\"An error occurred while removing the participant\"}"
            );
        }
    }

    @GetMapping("/bookings/{signature}")
    public String startBooking(@PathVariable String signature, Model model) {
        // Find booker by email signature
        var booker = bookerRepository.findByEmailSignature(signature).orElse(null);

        // Get active event
        var event = eventRepository.findByActiveIsTrue().orElse(null);

        // we found the Booker, and there is an active Event, so Booker can register Participant(s)
        if (booker != null && event != null) {
            // update booker validationTime if not set yet
            if (booker.getValidationTime() == null) {
                booker.setValidationTime(Instant.now());
                bookerRepository.save(booker);
            }

            var bookerParticipants = booker.getParticipants();

            // Create presentation event
            PresentationEvent presentationEvent = Utils.toPublicEvent(
                event,
                toPresentationActivitiesLimitedToBooker(event.getActivities(), bookerParticipants)
            );

            // Add attributes to model
            model.addAttribute("event", presentationEvent);
            model.addAttribute("booker", booker);

            // Return booker-activities template
            return "booker-activities";
        } else {
            // or the Booker is missing, or there is no active Event, so we go to `index`
            if (event != null) {
                // add the Event for index, if any
                PresentationEvent presentationEvent = Utils.toPublicEvent(
                    event,
                    toPresentationActivities(event.getActivities())
                );
                model.addAttribute("event", presentationEvent);
            }
            if (booker == null) {
                // set the error msg if no Booker found
                model.addAttribute("error", "The booker could not be retrieved from the DB");
            }
            return "index";
        }
    }

    // the booker can delete their email from our system, only if they never registered any participant:
    // we keep the registrations (and check-ins) history of the events
    enum BookerDeletionState {
        CONFIRM,
        DELETED,
        HAS_REGISTRATIONS,
        NOT_FOUND,
    }

    // only displays a confirmation: links in emails can be opened by mail scanners
    @GetMapping("/bookings/{signature}/delete")
    public String confirmBookerDeletion(@PathVariable String signature, Model model) {
        var state = bookerRepository
            .findByEmailSignature(signature)
            .map(booker -> {
                model.addAttribute("email", booker.getEmail());
                return activityParticipantRepository.existsByParticipantBookerEmail(booker.getEmail())
                    ? BookerDeletionState.HAS_REGISTRATIONS
                    : BookerDeletionState.CONFIRM;
            })
            .orElse(BookerDeletionState.NOT_FOUND);
        model.addAttribute("state", state.name());
        model.addAttribute("signature", signature);
        return "booker-delete";
    }

    @PostMapping("/bookings/{signature}/delete")
    public String deleteBooker(@PathVariable String signature, Model model) {
        var state = bookerRepository
            .findByEmailSignature(signature)
            .map(booker -> {
                model.addAttribute("email", booker.getEmail());
                if (activityParticipantRepository.existsByParticipantBookerEmail(booker.getEmail())) {
                    return BookerDeletionState.HAS_REGISTRATIONS;
                }
                // also deletes their participants, none of them being registered to an activity
                bookerRepository.delete(booker);
                LOGGER.info("Booker deleted their email from the system");
                return BookerDeletionState.DELETED;
            })
            .orElse(BookerDeletionState.NOT_FOUND);
        model.addAttribute("state", state.name());
        model.addAttribute("signature", signature);
        return "booker-delete";
    }

    // the configured address of the site (`APP_BASE_URL`, see `BaseUrlFilter`), else the one of the request
    static String retrieveBaseUrl(HttpServletRequest request) {
        if (request.getAttribute(BaseUrlFilter.ATTRIBUTE) instanceof String configured) {
            return configured;
        }
        String requestURL = request.getRequestURL().toString();
        String requestURI = request.getRequestURI();

        return requestURL.substring(0, requestURL.length() - requestURI.length()) + request.getContextPath();
    }

    /**
     * Why these children can not be registered (in the language of the page), else null: a child is in the ages of
     * its workshop (when the workshop has a type) and in one workshop only per event, waiting lists included.
     */
    String refusal(long eventId, Booker booker, List<ParticipantSubmission> submissions) {
        var registered = activityParticipantRepository.findAllActivityParticipantByEventIdAndBookerEmail(
            eventId,
            booker.getEmail()
        );
        var english = I18n.isEnglish();
        // the workshop of each child of the submissions, by child
        var workshops = new java.util.LinkedHashMap<String, Activity>();
        for (var submission : submissions) {
            var activity = activityRepository.findById(submission.activityId()).orElse(null);
            if (activity == null || activity.getEvent() == null || activity.getEvent().getId() != eventId) {
                continue;
            }
            if (!activity.acceptsBornIn(submission.yearOfBirth())) {
                return ageRefusal(activity, submission, english);
            }
            // the same child in another workshop: already registered, or in the same submission
            var other = registered
                .stream()
                .filter(r -> isSameParticipant(r.getParticipant(), submission))
                .map(ActivityParticipant::getActivity)
                .filter(a -> a.getId() != activity.getId())
                .findFirst()
                .orElse(null);
            var key =
                (submission.firstName() + "|" + submission.lastName()).toLowerCase(java.util.Locale.ROOT) +
                "|" +
                submission.yearOfBirth();
            var previous = workshops.putIfAbsent(key, activity);
            if (other == null && previous != null && previous.getId() != activity.getId()) {
                other = previous;
            }
            if (other != null) {
                return I18n.t("form.oneWorkshop", submission.firstName(), other.title(english));
            }
        }
        return null;
    }

    // « Léa will be 13 in 2026: “Robotics” is for children aged 8 to 10 » (strings: no « 2,026 »)
    private static String ageRefusal(Activity activity, ParticipantSubmission submission, boolean english) {
        var min = activity.getEffectiveMinAge();
        var max = activity.getEffectiveMaxAge();
        var key = min != null && max != null ? "form.ageRange" : min != null ? "form.ageMin" : "form.ageMax";
        var ages =
            min != null && max != null
                ? new String[] { String.valueOf(min), String.valueOf(max) }
                : new String[] { String.valueOf(min != null ? min : max) };
        var args = new java.util.ArrayList<Object>(
            List.of(
                submission.firstName(),
                String.valueOf(activity.ageInYearOfEvent(submission.yearOfBirth())),
                String.valueOf(activity.getEvent().getDate().getYear()),
                activity.title(english)
            )
        );
        args.addAll(List.of(ages));
        return I18n.t(key, args.toArray());
    }

    static boolean isSameParticipant(Participant p, ParticipantSubmission participantSub) {
        return (
            p.getLastName().equalsIgnoreCase(participantSub.lastName()) &&
            p.getFirstName().equalsIgnoreCase(participantSub.firstName()) &&
            p.getYearOfBirth() == participantSub.yearOfBirth()
        );
    }

    @DeleteMapping("/admin/activities/{activityId}/participants/{participantId}")
    public ResponseEntity<?> deleteParticipant(
        @PathVariable Long activityId,
        @PathVariable Long participantId,
        HttpServletRequest request
    ) {
        try {
            Activity activity = activityRepository
                .findById(activityId)
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));

            var nonWaitingBeforeRemoval = activity.getNonWaitingParticipants();

            var removed = activity
                .getParticipants()
                .removeIf(activityParticipant -> activityParticipant.getParticipant().getId() == participantId);
            if (!removed) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Participant not found in this activity\"}");
            }

            // Save the updated activity with merge to ensure the removal is persisted
            activityRepository.save(activity);

            activity = activityRepository
                .findById(activityId)
                .orElseThrow(() -> new EntityNotFoundException("Activity not found"));
            // only when a seat was freed (and not when removing a waiting participant): the first waiting participant
            // just got upgraded to non-waiting
            var upgraded = activity
                .getNonWaitingParticipants()
                .stream()
                .filter(activityParticipant -> !nonWaitingBeforeRemoval.contains(activityParticipant))
                .findFirst();
            if (upgraded.isPresent()) {
                ActivityParticipant upgradedActivityParticipant = upgraded.get();
                Booker upgradedParticipantBooker = upgradedActivityParticipant.getParticipant().getBooker();
                emailService.sendEmail(
                    Email.participantUpgraded(
                        upgradedParticipantBooker,
                        toPresentationParticipantActivity(upgradedActivityParticipant),
                        activity.getEvent(),
                        retrieveBaseUrl(request),
                        qrCodeService.generateQrCode(
                            retrieveBaseUrl(request) +
                                "/admin/bookings/" +
                                upgradedParticipantBooker.getEmailSignature()
                        )
                    )
                );
            }

            // Return success response
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            LOGGER.error("Error deleting participant from activity: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                "{\"message\":\"An error occurred while deleting the participant from" + " the activity\"}"
            );
        }
    }
}
