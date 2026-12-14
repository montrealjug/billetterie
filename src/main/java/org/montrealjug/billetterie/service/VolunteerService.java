// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.entity.MealOption;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.entity.VolunteerParticipation;
import org.montrealjug.billetterie.entity.VolunteerRole;
import org.montrealjug.billetterie.entity.WorkshopType;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.MealOptionRepository;
import org.montrealjug.billetterie.repository.VolunteerParticipationRepository;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.security.SessionRevocationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// volunteers are shared by all events; their participation (answer, meal, check-in) is per event
@Service
public class VolunteerService {

    public enum Audience {
        // every volunteer
        ALL,
        // volunteers checked in to the active event
        CHECKED_IN,
    }

    // the columns hold 255 characters: longer values are refused with a message, not a database error
    static final int MAX_NAME_LENGTH = 100;
    static final int MAX_DIET_NOTES_LENGTH = 255;
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final VolunteerRepository volunteerRepository;
    private final VolunteerParticipationRepository participationRepository;
    private final MealOptionRepository mealOptionRepository;
    private final EventRepository eventRepository;
    private final SignatureService signatureService;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;
    // the configured accounts (admin, actuator): a volunteer can't take their username
    private final Set<String> reservedUsernames;

    public VolunteerService(
        VolunteerRepository volunteerRepository,
        VolunteerParticipationRepository participationRepository,
        MealOptionRepository mealOptionRepository,
        EventRepository eventRepository,
        SignatureService signatureService,
        PasswordEncoder passwordEncoder,
        SessionRevocationService sessionRevocationService,
        @Value("${app.admin.admin-username:admin}") String adminUsername
    ) {
        this.volunteerRepository = volunteerRepository;
        this.participationRepository = participationRepository;
        this.mealOptionRepository = mealOptionRepository;
        this.eventRepository = eventRepository;
        this.signatureService = signatureService;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
        this.reservedUsernames = Set.of(adminUsername.toLowerCase(Locale.ROOT), "actuator");
    }

    public Optional<Volunteer> volunteerByUsername(String username) {
        return volunteerRepository.findByUsernameIgnoreCase(username);
    }

    public List<Volunteer> volunteers() {
        return volunteerRepository.findAllByOrderByLastNameAscFirstNameAsc();
    }

    public Volunteer volunteer(long id) {
        return volunteerRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Volunteer not found"));
    }

    public Optional<Volunteer> volunteerBySignature(String signature) {
        return volunteerRepository.findByEmailSignature(signature);
    }

    public Optional<Event> activeEvent() {
        return eventRepository.findByActiveIsTrue();
    }

    // creates or updates a volunteer; `id` is null for a creation
    @Transactional
    public Volunteer save(Long id, VolunteerForm form) {
        var volunteer = id == null ? new Volunteer() : volunteer(id);
        var firstName = strip(form.firstName());
        var lastName = strip(form.lastName());
        if (firstName == null && lastName == null) {
            throw new IllegalArgumentException("A name is required");
        }
        if (length(firstName) > MAX_NAME_LENGTH || length(lastName) > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("The name is too long (" + MAX_NAME_LENGTH + " characters max.)");
        }
        volunteer.setFirstName(firstName == null ? "" : firstName);
        volunteer.setLastName(lastName == null ? "" : lastName);
        applyEmail(volunteer, form.email());
        var previousUsername = volunteer.getUsername();
        var previousPasswordHash = volunteer.getPasswordHash();
        applyCredentials(volunteer, form.username(), form.password());
        changeDefaultWorkshop(volunteer, form.defaultWorkshopType());
        applyDiet(volunteer, form.diet(), form.allergies(), form.dietNotes());
        var saved = volunteerRepository.save(volunteer);
        // new credentials: the sessions opened with the old ones end
        if (
            !Objects.equals(previousUsername, saved.getUsername()) ||
            !Objects.equals(previousPasswordHash, saved.getPasswordHash())
        ) {
            sessionRevocationService.revokeSessions(previousUsername);
        }
        return saved;
    }

    private void applyEmail(Volunteer volunteer, String email) {
        var normalizedEmail = strip(email) == null ? null : email.strip().toLowerCase(Locale.ROOT);
        if (Objects.equals(normalizedEmail, volunteer.getEmail())) {
            return;
        }
        if (normalizedEmail != null) {
            if (!EMAIL.matcher(normalizedEmail).matches()) {
                throw new IllegalArgumentException("Invalid email address");
            }
            if (volunteerRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
                throw new IllegalArgumentException("A volunteer already uses this email address");
            }
        }
        volunteer.setEmail(normalizedEmail);
        // an invitation was sent to the previous address: it must not create the account of the new one
        volunteer.setAccountTokenHash(null);
        volunteer.setAccountTokenExpiry(null);
        // the personal link follows the email; prefixed so it can never be used as a booker link
        volunteer.setEmailSignature(normalizedEmail == null ? null : sign("volunteer:" + normalizedEmail));
    }

    private void applyCredentials(Volunteer volunteer, String username, String password) {
        var cleanUsername = strip(username);
        if (cleanUsername == null) {
            // no username: can't sign in anymore
            volunteer.setUsername(null);
            volunteer.setPasswordHash(null);
            return;
        }
        if (reservedUsernames.contains(cleanUsername.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("This username is reserved");
        }
        var sameUsername = volunteerRepository.findByUsernameIgnoreCase(cleanUsername);
        if (sameUsername.isPresent() && !sameUsername.get().getId().equals(volunteer.getId())) {
            throw new IllegalArgumentException("A volunteer already uses this username");
        }
        volunteer.setUsername(cleanUsername);
        if (password != null && !password.isEmpty()) {
            PasswordPolicy.check(cleanUsername, password);
            volunteer.setPasswordHash(passwordEncoder.encode(password));
            // the admin created the account: a pending invitation must not replace it
            volunteer.setAccountTokenHash(null);
            volunteer.setAccountTokenExpiry(null);
        } else if (volunteer.getPasswordHash() == null) {
            throw new IllegalArgumentException("A password is required to sign in");
        }
    }

    private static String strip(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }

    // set by the volunteer on their personal page
    @Transactional
    public Volunteer updateDiet(
        Volunteer volunteer,
        Volunteer.Diet diet,
        Set<Volunteer.Allergy> allergies,
        String dietNotes
    ) {
        applyDiet(volunteer, diet, allergies, dietNotes);
        return volunteerRepository.save(volunteer);
    }

    private static void applyDiet(
        Volunteer volunteer,
        Volunteer.Diet diet,
        Set<Volunteer.Allergy> allergies,
        String dietNotes
    ) {
        if (length(strip(dietNotes)) > MAX_DIET_NOTES_LENGTH) {
            throw new IllegalArgumentException(
                "The dietary notes are too long (" + MAX_DIET_NOTES_LENGTH + " characters max.)"
            );
        }
        volunteer.setDiet(diet);
        volunteer.setAllergies(allergies);
        volunteer.setDietNotes(dietNotes == null || dietNotes.isBlank() ? null : dietNotes.strip());
    }

    // an admin changes (or clears, with a null option) the meal of a volunteer for the active event
    @Transactional
    public VolunteerParticipation setMeal(long volunteerId, Long mealOptionId) {
        var event = activeEvent().orElseThrow(() -> new IllegalStateException("There is no active event"));
        var volunteer = volunteer(volunteerId);
        if (mealOptionId != null) {
            return chooseMeal(volunteer, event, mealOptionId);
        }
        var participation = participation(volunteer, event);
        participation.setMealOption(null);
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    @Transactional
    public void delete(long id) {
        var volunteer = volunteer(id);
        volunteerRepository.delete(volunteer);
        sessionRevocationService.revokeSessions(volunteer.getUsername());
    }

    // participation of each volunteer (by id) to the given event
    public Map<Long, VolunteerParticipation> participationsByVolunteer(Event event) {
        return participationRepository
            .findByEvent(event)
            .stream()
            .collect(Collectors.toMap(p -> p.getVolunteer().getId(), Function.identity()));
    }

    // number of events each volunteer (by id) was checked in to
    public Map<Long, Long> checkedInEventCounts() {
        return participationRepository
            .findAll()
            .stream()
            .filter(p -> p.getCheckInTime() != null)
            .collect(Collectors.groupingBy(p -> p.getVolunteer().getId(), Collectors.counting()));
    }

    public List<VolunteerParticipation> participations(Event event) {
        return participationRepository.findByEvent(event);
    }

    // admin check-in to the active event; a checked-in volunteer is obviously attending
    @Transactional
    public VolunteerParticipation checkIn(long volunteerId, boolean checked) {
        var event = activeEvent().orElseThrow(() -> new IllegalStateException("There is no active event"));
        var participation = participation(volunteer(volunteerId), event);
        participation.setCheckInTime(checked ? Instant.now() : null);
        if (checked) {
            participation.setAttending(true);
        }
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    // a volunteer's answer for the active event
    @Transactional
    public VolunteerParticipation answer(Volunteer volunteer, Event event, boolean attending) {
        return answer(volunteer, event, attending, attending);
    }

    // a volunteer's answer for the active event: the morning and/or the afternoon (neither: not coming)
    @Transactional
    public VolunteerParticipation answer(Volunteer volunteer, Event event, boolean morning, boolean afternoon) {
        var participation = participation(volunteer, event);
        participation.setPeriods(morning, afternoon);
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    @Transactional
    public VolunteerParticipation chooseMeal(Volunteer volunteer, Event event, long mealOptionId) {
        var mealOption = mealOptionRepository
            .findById(mealOptionId)
            .filter(option -> option.getEvent().getId() == event.getId())
            .orElseThrow(() -> new IllegalArgumentException("Unknown meal option"));
        var participation = participation(volunteer, event);
        participation.setMealOption(mealOption);
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    public Optional<VolunteerParticipation> findParticipation(Volunteer volunteer, Event event) {
        return participationRepository.findByVolunteerAndEvent(volunteer, event);
    }

    // the volunteers to email (the ones without email are left out)
    public List<Volunteer> recipients(Audience audience) {
        var volunteers = switch (audience) {
            case ALL -> volunteers();
            case CHECKED_IN -> activeEvent()
                .map(event ->
                    participationRepository
                        .findByEvent(event)
                        .stream()
                        .filter(p -> p.getCheckInTime() != null)
                        .map(VolunteerParticipation::getVolunteer)
                        .toList()
                )
                .orElse(List.of());
        };
        return volunteers.stream().filter(Volunteer::hasEmail).toList();
    }

    // the volunteers who came (checked in) or said they would: asked for their feedback on the event
    public List<Volunteer> feedbackRecipients(Event event) {
        return participationRepository
            .findByEvent(event)
            .stream()
            .filter(p -> p.getCheckInTime() != null || Boolean.TRUE.equals(p.getAttending()))
            .map(VolunteerParticipation::getVolunteer)
            // the feedback form is in the volunteer space: only the volunteers who can sign in
            .filter(volunteer -> volunteer.hasEmail() && volunteer.canSignIn())
            .toList();
    }

    // number of volunteers asked for their feedback, for each event (by id): one query for all the events
    public Map<Long, Long> feedbackRecipientCounts(List<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        return participationRepository
            .findByEventIn(events)
            .stream()
            .filter(p -> p.getCheckInTime() != null || Boolean.TRUE.equals(p.getAttending()))
            .filter(p -> p.getVolunteer().hasEmail() && p.getVolunteer().canSignIn())
            .collect(Collectors.groupingBy(p -> p.getEvent().getId(), Collectors.counting()));
    }

    // an admin changes the workshop of a volunteer for one event only (null: back to their default one);
    // their default workshop does not change
    @Transactional
    public VolunteerParticipation setWorkshop(Event event, long volunteerId, WorkshopType workshopType) {
        var participation = participation(volunteer(volunteerId), event);
        participation.setWorkshopType(workshopType);
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    // a workshop of an event a volunteer can choose: its type, its title in both languages and its ages (null: no limit)
    public record WorkshopChoice(WorkshopType type, String title, String titleEn, Integer minAge, Integer maxAge) {
        public String title(boolean english) {
            return english && titleEn != null && !titleEn.isBlank() ? titleEn : title;
        }
    }

    // the kinds of workshop of an event (the same in the morning and the afternoon), in the order of the types
    @Transactional(readOnly = true)
    public List<WorkshopChoice> workshopChoices(Event event) {
        var choices = new java.util.EnumMap<WorkshopType, WorkshopChoice>(WorkshopType.class);
        // the title of the first workshop (activities sorted by id) of each type
        eventRepository
            .findById(event.getId())
            .stream()
            .flatMap(found -> found.getActivities().stream())
            .forEach(activity ->
                activity
                    .getEffectiveWorkshopType()
                    .ifPresent(type ->
                        choices.putIfAbsent(
                            type,
                            new WorkshopChoice(
                                type,
                                activity.getTitle(),
                                activity.title(true),
                                activity.getEffectiveMinAge(),
                                activity.getEffectiveMaxAge()
                            )
                        )
                    )
            );
        return List.copyOf(choices.values());
    }

    // the volunteer chooses where they help at this event (their personal page), among its workshops;
    // null: wherever the team needs them (their default workshop)
    @Transactional
    public VolunteerParticipation chooseWorkshop(Volunteer volunteer, Event event, WorkshopType workshopType) {
        if (
            workshopType != null &&
            workshopChoices(event)
                .stream()
                .noneMatch(choice -> choice.type() == workshopType)
        ) {
            throw new IllegalArgumentException("There is no such workshop at this event");
        }
        var participation = participation(volunteer, event);
        participation.setWorkshopType(workshopType);
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    // an admin changes the role of a volunteer; their roles are read when they sign in, so their sessions end:
    // a removed right stops at once, a new one comes with their next sign in
    @Transactional
    public Volunteer setRole(long volunteerId, VolunteerRole role) {
        var volunteer = volunteer(volunteerId);
        if (volunteer.getRole() == role) {
            return volunteer;
        }
        volunteer.setRole(role);
        var saved = volunteerRepository.save(volunteer);
        sessionRevocationService.revokeSessions(saved.getUsername());
        return saved;
    }

    // the « moderators » of before the roles check the children in: they become Check-in (once, at start)
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    @Transactional
    public void moderatorsBecomeCheckIn() {
        volunteerRepository.findAll().forEach(volunteer -> {
            if (volunteer.isModerator()) {
                if (volunteer.getRole() == VolunteerRole.VOLUNTEER) {
                    volunteer.setRole(VolunteerRole.CHECKIN);
                }
                volunteer.setModerator(false);
                volunteerRepository.save(volunteer);
            }
        });
    }

    // an admin changes the workshop where the volunteer helps by default (the events to come follow it)
    @Transactional
    public Volunteer setDefaultWorkshop(long volunteerId, WorkshopType workshopType) {
        var volunteer = volunteer(volunteerId);
        changeDefaultWorkshop(volunteer, workshopType);
        return volunteerRepository.save(volunteer);
    }

    // the past events, and the ones with a feedback, keep the workshop where the volunteer was: it is written on
    // their participation before the default one changes
    private void changeDefaultWorkshop(Volunteer volunteer, WorkshopType workshopType) {
        var previous = volunteer.getDefaultWorkshopType();
        if (previous == workshopType) {
            return;
        }
        if (volunteer.getId() != null && previous != null) {
            var today = LocalDate.now(Event.ZONE);
            participationRepository
                .findByVolunteer(volunteer)
                .stream()
                .filter(p -> p.getWorkshopType() == null)
                .filter(
                    p -> p.hasFeedback() || (p.getEvent().getDate() != null && p.getEvent().getDate().isBefore(today))
                )
                .forEach(p -> {
                    p.setWorkshopType(previous);
                    participationRepository.save(p);
                });
        }
        volunteer.setDefaultWorkshopType(workshopType);
    }

    @Transactional
    // the feedback is asked to the volunteers who came (or said they would), see `feedbackRecipients`
    public boolean canGiveFeedback(Volunteer volunteer, Event event) {
        return findParticipation(volunteer, event).filter(VolunteerParticipation::isComing).isPresent();
    }

    public VolunteerParticipation saveFeedback(Volunteer volunteer, Event event, int rating, String comment) {
        var participation = findParticipation(volunteer, event)
            .filter(VolunteerParticipation::isComing)
            .orElseThrow(() -> new IllegalStateException("Only the volunteers of the event give a feedback"));
        participation.setFeedback(rating, comment);
        // the feedback is on the workshop where the volunteer was at this event, even if their default one changes
        participation.setWorkshopType(participation.getEffectiveWorkshopType());
        participation.setUpdateTime(Instant.now());
        return participationRepository.save(participation);
    }

    public Optional<Event> event(long eventId) {
        return eventRepository.findById(eventId);
    }

    /**
     * Creates the volunteers of a CSV import; the ones already known (same email, or same name without email)
     * are skipped, as a re-import of the same file must not create duplicates.
     */
    @Transactional
    public ImportResult importVolunteers(List<VolunteerCsvParser.Row> rows) {
        var known = new ArrayList<>(volunteers());
        var created = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        for (var row : rows) {
            var fullName = (row.firstName() + " " + row.lastName()).strip();
            var duplicate = known
                .stream()
                .anyMatch(volunteer ->
                    row.email() != null
                        ? row.email().equalsIgnoreCase(volunteer.getEmail())
                        : VolunteerCsvParser.sameName(volunteer.getFullName(), fullName)
                );
            if (duplicate) {
                skipped.add(fullName);
                continue;
            }
            try {
                known.add(save(null, VolunteerForm.of(row.firstName(), row.lastName(), row.email())));
                created.add(fullName);
            } catch (IllegalArgumentException e) {
                skipped.add(fullName + " (" + e.getMessage() + ")");
            }
        }
        return new ImportResult(created, skipped);
    }

    public record ImportResult(List<String> created, List<String> skipped) {}

    // --- meal options of an event ---------------------------------------------------------------

    public List<MealOption> mealOptions(Event event) {
        return mealOptionRepository.findByEventOrderByPositionAscIdAsc(event);
    }

    @Transactional
    public MealOption addMealOption(Event event, String label) {
        var cleanLabel = label == null ? "" : label.strip();
        if (cleanLabel.isEmpty()) {
            throw new IllegalArgumentException("The meal option needs a label");
        }
        var option = new MealOption();
        option.setEvent(event);
        option.setLabel(cleanLabel);
        option.setPosition(mealOptions(event).size());
        return mealOptionRepository.save(option);
    }

    @Transactional
    public MealOption renameMealOption(Event event, long optionId, String label) {
        var option = mealOption(event, optionId);
        var cleanLabel = label == null ? "" : label.strip();
        if (cleanLabel.isEmpty()) {
            throw new IllegalArgumentException("The meal option needs a label");
        }
        option.setLabel(cleanLabel);
        return mealOptionRepository.save(option);
    }

    // the volunteers who chose it will have to choose again
    @Transactional
    public void deleteMealOption(Event event, long optionId) {
        var option = mealOption(event, optionId);
        participationRepository
            .findByEvent(event)
            .stream()
            .filter(p -> option.equals(p.getMealOption()))
            .forEach(p -> {
                p.setMealOption(null);
                participationRepository.save(p);
            });
        mealOptionRepository.delete(option);
    }

    private MealOption mealOption(Event event, long optionId) {
        return mealOptionRepository
            .findById(optionId)
            .filter(option -> option.getEvent().getId() == event.getId())
            .orElseThrow(() -> new EntityNotFoundException("Meal option not found"));
    }

    private VolunteerParticipation participation(Volunteer volunteer, Event event) {
        return participationRepository.findByVolunteerAndEvent(volunteer, event).orElseGet(() -> {
            var participation = new VolunteerParticipation();
            participation.setVolunteer(volunteer);
            participation.setEvent(event);
            return participation;
        });
    }

    private String sign(String content) {
        try {
            return signatureService.signAndTrim(content);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to sign the volunteer email", e);
        }
    }
}
