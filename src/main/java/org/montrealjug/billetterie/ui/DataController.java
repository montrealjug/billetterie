// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.Event;
import org.montrealjug.billetterie.repository.EventRepository;
import org.montrealjug.billetterie.repository.VolunteerParticipationRepository;
import org.montrealjug.billetterie.service.ExpenseService;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

// statistics on the events, filtered by date: attendance, no-shows, returning families, workshops, ages, volunteers
@Controller
@RequestMapping("/admin/data")
public class DataController {

    private static final ZoneId EVENT_ZONE = Event.ZONE;

    private final EventRepository eventRepository;
    private final VolunteerParticipationRepository volunteerParticipationRepository;

    private final ExpenseService expenseService;

    public DataController(
        EventRepository eventRepository,
        VolunteerParticipationRepository volunteerParticipationRepository,
        ExpenseService expenseService
    ) {
        this.eventRepository = eventRepository;
        this.volunteerParticipationRepository = volunteerParticipationRepository;
        this.expenseService = expenseService;
    }

    /**
     * @param seats       children with a seat (waiting list excluded)
     * @param checkedIn   children checked in (a waiting child checked in got a seat on the day)
     * @param noShows     children with a seat not checked in; null for an event that did not take place yet
     * @param families    distinct bookers with at least one seated child
     * @param returning   of those, the families who already came to a previous event
     */
    public record EventStats(
        Event event,
        boolean past,
        int capacity,
        int seats,
        int checkedIn,
        Integer noShows,
        int waiting,
        int families,
        int returning,
        long volunteersAttending,
        long volunteersCheckedIn
    ) {
        public int fillPercent() {
            return percent(seats, capacity);
        }

        public Integer noShowPercent() {
            return noShows == null ? null : percent(noShows, seats);
        }

        public int returningPercent() {
            return percent(returning, families);
        }

        // seated children not checked in yet, for an event to come
        public int upcoming() {
            return past ? 0 : Math.max(0, seats - checkedIn);
        }
    }

    public record WorkshopStats(String title, String time, int capacity, int seats, int checkedIn, int waiting) {
        public int fillPercent() {
            return percent(seats, capacity);
        }
    }

    public record Kpis(
        int events,
        int registrations,
        int uniqueChildren,
        int uniqueFamilies,
        Integer noShowPercent,
        Integer returningPercent,
        long volunteerCheckIns
    ) {}

    @GetMapping("")
    @Transactional(readOnly = true)
    // filter: all events (no parameter), one year, or one event
    public String data(
        @RequestParam(required = false) Integer year,
        @RequestParam(name = "event", required = false) Long eventId,
        Model model
    ) {
        var today = LocalDate.now(EVENT_ZONE);
        // chronological, all events: the returning families need the history before the filtered range
        var allEvents = new ArrayList<Event>();
        eventRepository.findAllByOrderByDateDescIdDesc().forEach(allEvents::add);
        allEvents.removeIf(event -> event.getDate() == null);
        Collections.reverse(allEvents);

        var volunteerParticipations = volunteerParticipationRepository.findAll();

        var stats = new ArrayList<EventStats>();
        var seenFamilies = new HashSet<String>();
        // child id -> age at the last filtered event they attended
        var childAges = new HashMap<Long, Integer>();
        var families = new HashSet<String>();
        for (var event : allEvents) {
            var seated = event
                .getActivities()
                .stream()
                .flatMap(a -> a.getNonWaitingParticipants().stream())
                .toList();
            var waiting = event
                .getActivities()
                .stream()
                .flatMap(a -> a.getWaitingParticipants().stream())
                .toList();
            var eventFamilies = seated
                .stream()
                .map(ap -> ap.getParticipant().getBooker().getEmail())
                .collect(Collectors.toSet());
            var inRange =
                eventId != null ? event.getId() == eventId : year == null || event.getDate().getYear() == year;
            if (inRange) {
                var past = event.getDate().isBefore(today);
                var checkedIn = (int) java.util.stream.Stream.concat(seated.stream(), waiting.stream())
                    .filter(ap -> ap.getCheckInTime() != null)
                    .count();
                var seatedNoShows = (int) seated
                    .stream()
                    .filter(ap -> ap.getCheckInTime() == null)
                    .count();
                var eventVolunteers = volunteerParticipations
                    .stream()
                    .filter(p -> p.getEvent().getId() == event.getId())
                    .toList();
                stats.add(
                    new EventStats(
                        event,
                        past,
                        event.getActivities().stream().mapToInt(Activity::getMaxParticipants).sum(),
                        seated.size(),
                        checkedIn,
                        past ? seatedNoShows : null,
                        waiting.size(),
                        eventFamilies.size(),
                        (int) eventFamilies.stream().filter(seenFamilies::contains).count(),
                        eventVolunteers
                            .stream()
                            .filter(p -> Boolean.TRUE.equals(p.getAttending()))
                            .count(),
                        eventVolunteers
                            .stream()
                            .filter(p -> p.getCheckInTime() != null)
                            .count()
                    )
                );
                families.addAll(eventFamilies);
                for (ActivityParticipant ap : seated) {
                    childAges.put(
                        ap.getParticipant().getId(),
                        event.getDate().getYear() - ap.getParticipant().getYearOfBirth()
                    );
                }
            }
            seenFamilies.addAll(eventFamilies);
        }

        var pastStats = stats.stream().filter(EventStats::past).toList();
        var pastSeats = pastStats.stream().mapToInt(EventStats::seats).sum();
        var pastNoShows = pastStats
            .stream()
            .mapToInt(s -> s.noShows() == null ? 0 : s.noShows())
            .sum();
        var totalFamilies = stats.stream().mapToInt(EventStats::families).sum();
        var totalReturning = stats.stream().mapToInt(EventStats::returning).sum();
        var kpis = new Kpis(
            stats.size(),
            stats.stream().mapToInt(EventStats::seats).sum(),
            childAges.size(),
            families.size(),
            pastSeats == 0 ? null : percent(pastNoShows, pastSeats),
            totalFamilies == 0 ? null : percent(totalReturning, totalFamilies),
            stats.stream().mapToLong(EventStats::volunteersCheckedIn).sum()
        );

        // ages 3 to 16, with the empty ones, so the distribution keeps its shape
        var ages = new TreeMap<Integer, Long>();
        if (!childAges.isEmpty()) {
            var minAge = Math.max(0, childAges.values().stream().mapToInt(Integer::intValue).min().orElse(0));
            var maxAge = childAges.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            for (int age = minAge; age <= maxAge; age++) {
                ages.put(age, 0L);
            }
            childAges.values().forEach(age -> ages.merge(age, 1L, Long::sum));
        }

        // workshops of the most recent filtered event
        var latest = stats.isEmpty() ? null : stats.getLast().event();
        var workshops =
            latest == null
                ? List.<WorkshopStats>of()
                : latest
                      .getActivities()
                      .stream()
                      .sorted(
                          Comparator.comparing(Activity::getStartTime, Comparator.nullsLast(Comparator.naturalOrder()))
                      )
                      .map(activity ->
                          new WorkshopStats(
                              activity.getTitle(),
                              activity.getStartTime() == null ? "" : activity.getStartTime().toLocalTime().toString(),
                              activity.getMaxParticipants(),
                              activity.getNonWaitingParticipants().size(),
                              (int) activity
                                  .getParticipants()
                                  .stream()
                                  .filter(ap -> ap.getCheckInTime() != null)
                                  .count(),
                              activity.getWaitingParticipants().size()
                          )
                      )
                      .toList();

        // filter choices: the years with events, and the events (most recent first)
        var eventsNewestFirst = new ArrayList<>(allEvents);
        Collections.reverse(eventsNewestFirst);
        model.addAttribute(
            "years",
            eventsNewestFirst
                .stream()
                .map(e -> e.getDate().getYear())
                .distinct()
                .toList()
        );
        model.addAttribute("events", eventsNewestFirst);
        model.addAttribute("selectedYear", eventId == null ? year : null);
        model.addAttribute("selectedEvent", eventId);
        model.addAttribute("stats", stats);
        model.addAttribute("kpis", kpis);
        model.addAttribute("ages", ages);
        model.addAttribute("latest", latest);
        model.addAttribute("workshops", workshops);
        // the volunteers' expenses: of the event, else of the year of their receipt, else all
        model.addAttribute(
            "expenses",
            ExpenseStats.of(expenseService.allReceipts(), receipt ->
                eventId != null
                    ? receipt.getEvent() != null && receipt.getEvent().getId() == eventId
                    : year == null || receipt.getPurchaseDate().getYear() == year
            )
        );
        return "data";
    }

    static int percent(int part, int total) {
        return total == 0 ? 0 : Math.round((part * 100f) / total);
    }
}
