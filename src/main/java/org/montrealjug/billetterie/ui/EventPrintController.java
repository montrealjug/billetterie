// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import java.util.Comparator;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.exception.EntityNotFoundException;
import org.montrealjug.billetterie.repository.EventRepository;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// printable participants and waiting lists of an event, to manage the event on paper
@Controller
public class EventPrintController {

    private final EventRepository eventRepository;

    public EventPrintController(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @GetMapping("/admin/events/{eventId}/print")
    @Transactional(readOnly = true)
    public String print(@PathVariable long eventId, Model model) {
        var event = eventRepository.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event not found"));
        var activities = event
            .getActivities()
            .stream()
            .sorted(
                Comparator.comparing(
                    Activity::getStartTime,
                    Comparator.nullsLast(Comparator.naturalOrder())
                ).thenComparing(Activity::getId)
            )
            .toList();
        model.addAttribute("event", event);
        model.addAttribute("activities", activities);
        return "event-print";
    }
}
