@import org.montrealjug.billetterie.entity.ActivityParticipant
@import org.montrealjug.billetterie.entity.Activity
@import org.montrealjug.billetterie.ui.PresentationEvent
@import org.montrealjug.billetterie.ui.PresentationActivity
@import java.time.format.DateTimeFormatter
@import java.time.LocalDate
@import java.time.LocalTime
@import java.util.List
@import java.util.Map
@import java.util.TreeMap
@import java.util.stream.Collectors

@param List<PresentationEvent> events
@param org.montrealjug.billetterie.email.EmailTexts participantsTexts
@param org.montrealjug.billetterie.email.EmailTexts waitingListTexts
@param org.montrealjug.billetterie.email.EmailTexts feedbackTexts = org.montrealjug.billetterie.email.EmailTexts.NONE
@param Map<Long, Long> feedbackRecipients = Map.of()
@param org.montrealjug.billetterie.email.EmailTexts parentsFeedbackTexts = org.montrealjug.billetterie.email.EmailTexts.NONE
@param org.montrealjug.billetterie.email.EmailTexts attendanceTexts = org.montrealjug.billetterie.email.EmailTexts.NONE
@param Map<Long, List<org.montrealjug.billetterie.service.BookerFeedbackService.FeedbackRow>> parentsFeedbacks = Map.of()
@param Map<Long, Map<Long, org.montrealjug.billetterie.service.ParticipantNoteService.NoteSummary>> noteSummaries = Map.of()
@param java.util.Set<String> blacklistedEmails = java.util.Set.of()
<%-- the volunteer space: the event of the day without the admin actions, with comment / report on each child --%>
@param boolean volunteerView = false
<%-- the volunteer space: true for the moderators (and the admins), who check the children in and out --%>
@param boolean canCheckIn = false
<%-- the texts split automatically in French and English (see `LanguageSplit`), each with its edit link --%>
@param List<org.montrealjug.billetterie.ui.EventsController.TranslationToCheck> translationsToCheck = List.of()
<%-- the active event's sendings of the workflow (admins only; null: not shown), see `BookersController.ParentSendings` --%>
@param org.montrealjug.billetterie.ui.BookersController.ParentSendings parentSendings = null
@param org.montrealjug.billetterie.ui.EventsController.VolunteerSendings volunteerSendings = null

@template.layouts.admin_layout(title = volunteerView ? "Event of the day" : "Event List", volunteerSpace = volunteerView, headerActions = @`
    <a href="/admin/events/createEvent"
       class="inline-block shadow-2xs font-semibold text-sm md:text-base px-2 py-1 md:px-3 md:py-2 rounded-md border-2 border-white border-dashed hover:bg-white hover:text-d4k-orange">
        + Create Event
    </a>
    <%-- the workshops every new event gets --%>
    <a href="/admin/defaults"
       class="inline-block shadow-2xs font-semibold text-sm md:text-base px-2 py-1 md:px-3 md:py-2 rounded-md border-2 border-white border-dashed hover:bg-white hover:text-d4k-orange">
        ⚙ Defaults
    </a>
`, content = @`

    <div class="flex flex-col items-center justify-center">
        <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">
            @if(!volunteerView && !translationsToCheck.isEmpty())
                <%-- folded: the list can be long; it empties as each text is saved from its form --%>
                <details class="mb-4 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900" data-translations-to-check>
                    <summary class="cursor-pointer font-semibold">⚠ ${translationsToCheck.size()} French / English text(s) to check</summary>
                    <p class="mt-2">These texts were split automatically from the old « Français / English » ones. Open each one, check both languages, then save.</p>
                    <ul class="mt-2 list-disc pl-5">
                        @for(var item : translationsToCheck)
                            <li><a href="${item.link()}" class="underline hover:text-amber-700">${item.label()}</a></li>
                        @endfor
                    </ul>
                </details>
            @endif
            @if(volunteerView && events.isEmpty())
                <p class="text-gray-600">Aucun événement en cours. / No event in progress.</p>
            @endif
            @for(PresentationEvent event: events)
            !{var isPast = event.date().isBefore(LocalDate.now()); }
            <%-- activities grouped by start time (sorted), morning = before noon --%>
            !{Map<LocalTime, List<PresentationActivity>> activitiesByTime = event.activities().stream()
                .collect(Collectors.groupingBy(PresentationActivity::time, TreeMap::new, Collectors.toList())); }
            !{var morningCount = event.activities().stream().filter(a -> a.time().isBefore(LocalTime.NOON)).count(); }
            !{var afternoonCount = event.activities().size() - morningCount; }
            !{var seatsTaken = event.activities().stream().mapToInt(a -> a.participants().size()).sum(); }
            !{var seatsTotal = event.activities().stream().mapToInt(PresentationActivity::maxParticipants).sum(); }
            !{var waitingTotal = event.activities().stream().mapToInt(a -> a.waitingParticipants().size()).sum(); }
            <%-- the volunteers always see their event of the day open --%>
            <details class="bg-gray-100 p-3 rounded-md shadow mb-4" open="${Boolean.TRUE.equals(event.active()) || !isPast || volunteerView}">
                <%-- compact header: title, status, date and location on one line --%>
                <summary class="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 cursor-pointer select-none">
                    <div class="flex flex-wrap items-center gap-x-3 gap-y-1 min-w-0">
                        <h2 class="text-lg font-semibold text-gray-700">${event.title()}</h2>
                        @if(event.active())
                            <span class="text-xs px-2 py-0.5 rounded bg-green-100 text-green-800">Active</span>
                        @else
                            <span class="text-xs px-2 py-0.5 rounded bg-gray-200 text-gray-700">Not active</span>
                        @endif
                        <span class="text-sm text-gray-500">
                            ${event.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}@if(event.location() != null && !event.location().isBlank()) · ${event.location()}@endif
                        </span>
                    </div>
                    <span class="text-sm font-semibold ${isPast ? "text-orange-600" : "text-green-700"}">
                        ${isPast ? "Past event" : "Upcoming"} <span class="text-gray-500 font-normal">&gt;</span>
                    </span>
                </summary>

                <div class="mt-2">
                    <%-- the stats, then the event actions grouped by who they are for --%>
                    <div class="flex flex-col gap-2">
                        <div class="flex flex-wrap gap-x-4 gap-y-1 text-sm text-gray-600">
                            <span>${event.activities().size()} activities</span>
                            <span>${seatsTaken}/${seatsTotal} seats taken</span>
                            <span class="${waitingTotal > 0 ? "text-orange-600" : ""}">${waitingTotal} on waiting lists</span>
                        </div>
                        @if(!volunteerView)
                        <%-- contact the parents: one email per parent, the default message has this event's values --%>
                        !{var participantParents = event.activities().stream().flatMap(a -> a.participants().stream()).map(ap -> ap.getParticipant().getBooker().getEmail()).distinct().count(); }
                        !{var waitingParents = event.activities().stream().flatMap(a -> a.waitingParticipants().stream()).map(ap -> ap.getParticipant().getBooker().getEmail()).distinct().count(); }
                        !{var eventVariables = Map.of("event", event.title(), "eventDate", event.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))); }
                        !{var participantsDefaults = participantsTexts.withVariables(eventVariables); }
                        !{var waitingDefaults = waitingListTexts.withVariables(eventVariables); }
                        <textarea hidden id="email-default-${event.id()}-PARTICIPANTS-subject">${participantsDefaults.subject()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-PARTICIPANTS-body">${participantsDefaults.body()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-WAITING_LIST-subject">${waitingDefaults.subject()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-WAITING_LIST-body">${waitingDefaults.body()}</textarea>
                        !{var feedbackDefaults = feedbackTexts.withVariables(eventVariables); }
                        !{var feedbackCount = feedbackRecipients.getOrDefault(event.id(), 0L); }
                        <textarea hidden id="email-default-${event.id()}-FEEDBACK-subject">${feedbackDefaults.subject()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-FEEDBACK-body">${feedbackDefaults.body()}</textarea>
                        <%-- the parents of the children who came (checked in), but the blacklisted ones: same as the server --%>
                        !{var checkedInParents = event.activities().stream().flatMap(a -> a.participants().stream()).filter(ap -> ap.getCheckInTime() != null).map(ap -> ap.getParticipant().getBooker().getEmail()).filter(email -> !blacklistedEmails.contains(email)).distinct().count(); }
                        !{var parentsFeedbackDefaults = parentsFeedbackTexts.withVariables(eventVariables); }
                        <textarea hidden id="email-default-${event.id()}-CHECKED_IN-subject">${parentsFeedbackDefaults.subject()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-CHECKED_IN-body">${parentsFeedbackDefaults.body()}</textarea>
                        <%-- the parents asked to confirm the presence: a child with a seat not confirmed yet (same as the server) --%>
                        !{var attendanceParents = event.activities().stream().flatMap(a -> a.participants().stream()).filter(ap -> ap.getConfirmationTime() == null).map(ap -> ap.getParticipant().getBooker().getEmail()).distinct().count(); }
                        !{var confirmedChildren = event.activities().stream().flatMap(a -> a.participants().stream()).filter(ap -> ap.getConfirmationTime() != null).count(); }
                        !{var attendanceDefaults = attendanceTexts.withVariables(eventVariables); }
                        <textarea hidden id="email-default-${event.id()}-ATTENDANCE-subject">${attendanceDefaults.subject()}</textarea>
                        <textarea hidden id="email-default-${event.id()}-ATTENDANCE-body">${attendanceDefaults.body()}</textarea>
                        <%-- the whole workflow on the active event: the sendings of the Bookers and Volunteers pages too --%>
                        !{var parentWorkflow = parentSendings != null && Boolean.TRUE.equals(event.active()); }
                        !{var volunteerWorkflow = volunteerSendings != null && Boolean.TRUE.equals(event.active()); }
                        @if(parentWorkflow)
                            <textarea hidden id="email-default-${event.id()}-NEVER_SEATED-subject">${parentSendings.neverSeatedTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-NEVER_SEATED-body">${parentSendings.neverSeatedTexts().body()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-PROMOTION-subject">${parentSendings.promotionTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-PROMOTION-body">${parentSendings.promotionTexts().body()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-WITHOUT_CHILD-subject">${parentSendings.withoutChildTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-WITHOUT_CHILD-body">${parentSendings.withoutChildTexts().body()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-LAST_REMINDER-subject">${parentSendings.lastReminderTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-LAST_REMINDER-body">${parentSendings.lastReminderTexts().body()}</textarea>
                        @endif
                        @if(volunteerWorkflow)
                            <textarea hidden id="email-default-${event.id()}-VOLUNTEERS_ALL-subject">${volunteerSendings.allTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-VOLUNTEERS_ALL-body">${volunteerSendings.allTexts().body()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-VOLUNTEERS_CHECKED_IN-subject">${volunteerSendings.checkedInTexts().subject()}</textarea>
                            <textarea hidden id="email-default-${event.id()}-VOLUNTEERS_CHECKED_IN-body">${volunteerSendings.checkedInTexts().body()}</textarea>
                        @endif
                        !{var emailButton = "inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300"; }
                        !{var stepNumber = "font-bold text-d4k-orange"; }
                        !{var count = "text-xs text-gray-500 bg-gray-100 rounded px-1.5"; }
                        <div class="flex flex-col gap-2 text-sm">
                            <%-- the parents: the emails of the workflow, numbered from left to right in the order they are sent
                                 (all sent by hand); then the free messages, at any time --%>
                            <div class="flex flex-col sm:flex-row sm:items-center gap-1 sm:gap-2">
                                <span class="text-xs font-semibold uppercase tracking-wide text-gray-500 sm:w-24 shrink-0">Parents</span>
                                <div class="flex flex-wrap items-center gap-1.5" data-parent-workflow>
                                    @if(parentWorkflow)
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="NEVER_SEATED" data-recipients="${parentSendings.neverSeated()}"
                                                data-contacted-first="${parentSendings.contactedFirst()}"
                                                title="① When the registrations open, before ②: the parents whose children never got a seat (always on a waiting list, or never registered). Once per parent: ${parentSendings.contactedFirst()} already contacted">
                                            <span class="${stepNumber}">①</span> ✉ Never got a seat <span class="${count}">${parentSendings.neverSeated()}</span>
                                            @if(parentSendings.contactedFirst() > 0)<span class="text-xs text-green-700 bg-green-50 rounded px-1.5">✓ ${parentSendings.contactedFirst()}</span>@endif
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="PROMOTION" data-recipients="${parentSendings.promotion()}"
                                                data-no-shows="${parentSendings.promotionNoShows()}" data-contacted-first="${parentSendings.contactedFirst()}"
                                                title="② Right after ①: every parent with a confirmed email, but the ones already contacted with ① (not the blacklisted nor the unsubscribed ones)">
                                            <span class="${stepNumber}">②</span> ✉ All bookers but ① <span class="${count}">${parentSendings.promotion()}</span>
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="WITHOUT_CHILD" data-recipients="${parentSendings.withoutChild()}"
                                                title="③ About a week later: the parents who left their email since the previous event but registered no child">
                                            <span class="${stepNumber}">③</span> ✉ 🚸 Without child <span class="${count}">${parentSendings.withoutChild()}</span>
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                    @endif
                                    <button type="button" class="${emailButton}"
                                            data-contact-event="${event.id()}" data-audience="ATTENDANCE" data-recipients="${attendanceParents}"
                                            title="④ 3 days before: ask the parents of the seated children to confirm that they come (${confirmedChildren} child(ren) confirmed)">
                                        <span class="${stepNumber}">④</span> ✉ Confirm <span class="${count}">${attendanceParents}</span>
                                        @if(confirmedChildren > 0)<span class="text-xs text-green-700 bg-green-50 rounded px-1.5">✓ ${confirmedChildren}</span>@endif
                                    </button>
                                    <span class="text-gray-400" aria-hidden="true">→</span>
                                    @if(parentWorkflow)
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="LAST_REMINDER" data-recipients="${parentSendings.lastReminder()}"
                                                title="⑤ The day before: every parent with registered children, their list of children and their QR code">
                                            <span class="${stepNumber}">⑤</span> ✉ Last reminder <span class="${count}">${parentSendings.lastReminder()}</span>
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                    @endif
                                    <button type="button" class="${emailButton}"
                                            data-contact-event="${event.id()}" data-audience="CHECKED_IN" data-recipients="${checkedInParents}"
                                            title="⑥ After the event: ask the parents of the children who came (checked in) for their feedback">
                                        <span class="${stepNumber}">⑥</span> ✉ Feedback <span class="${count}">${checkedInParents}</span>
                                    </button>
                                    <span class="ml-2 pl-2 border-l border-gray-300 text-xs text-gray-500">Anytime:</span>
                                    <button type="button" class="${emailButton}"
                                            data-contact-event="${event.id()}" data-audience="PARTICIPANTS" data-recipients="${participantParents}"
                                            title="At any time: a message to the parents of the children with a seat">
                                        ✉ Participants <span class="${count}">${participantParents}</span>
                                    </button>
                                    <button type="button" class="${emailButton}"
                                            data-contact-event="${event.id()}" data-audience="WAITING_LIST" data-recipients="${waitingParents}"
                                            title="At any time: a message to the parents of the children on a waiting list">
                                        ✉ Waiting list <span class="${count}">${waitingParents}</span>
                                    </button>
                                </div>
                            </div>
                            <%-- the volunteers: their workshops, their meals, their feedback --%>
                            <div class="flex flex-col sm:flex-row sm:items-center gap-1 sm:gap-2">
                                <span class="text-xs font-semibold uppercase tracking-wide text-gray-500 sm:w-24 shrink-0">Volunteers</span>
                                <div class="flex flex-wrap items-center gap-1.5" data-volunteer-workflow>
                                    @if(volunteerWorkflow)
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="VOLUNTEERS_ALL" data-recipients="${volunteerSendings.all()}"
                                                title="① When the event is set: every volunteer, with their personal page (morning / afternoon, workshop, meal)">
                                            <span class="${stepNumber}">①</span> ✉ All volunteers <span class="${count}">${volunteerSendings.all()}</span>
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                    @endif
                                    <a href="/admin/events/${event.id()}/volunteers" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300"
                                       title="Volunteers per workshop and their minimum">
                                        👥 Workshops
                                    </a>
                                    <a href="/admin/events/${event.id()}/meals" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300"
                                       title="The meal options and the volunteers' choices">
                                        🍽 Meals
                                    </a>
                                    <span class="text-gray-400" aria-hidden="true">→</span>
                                    @if(volunteerWorkflow)
                                        <button type="button" class="${emailButton}"
                                                data-contact-event="${event.id()}" data-audience="VOLUNTEERS_CHECKED_IN" data-recipients="${volunteerSendings.checkedIn()}"
                                                title="② On the day: the volunteers checked in">
                                            <span class="${stepNumber}">②</span> ✉ Checked in <span class="${count}">${volunteerSendings.checkedIn()}</span>
                                        </button>
                                        <span class="text-gray-400" aria-hidden="true">→</span>
                                    @endif
                                    <button type="button" class="${emailButton}"
                                            data-contact-event="${event.id()}" data-audience="FEEDBACK" data-recipients="${feedbackCount}"
                                            title="③ After the event: ask the volunteers of the event for their feedback">
                                        <span class="${stepNumber}">③</span> ✉ Feedback <span class="${count}">${feedbackCount}</span>
                                    </button>
                                </div>
                            </div>
                            <%-- the event itself --%>
                            <div class="flex flex-col sm:flex-row sm:items-center gap-1 sm:gap-2">
                                <span class="text-xs font-semibold uppercase tracking-wide text-gray-500 sm:w-24 shrink-0">Event</span>
                                <div class="flex flex-wrap gap-1.5">
                                    <a href="/admin/events/${event.id()}/createActivity" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300">＋ Activity</a>
                                    <a href="/admin/events/${event.id()}/print" target="_blank" rel="noopener" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300"
                                       title="Printable participants and waiting lists">
                                        🖨 Print
                                    </a>
                                    <a href="/admin/events/${event.id()}/status" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300" title="Check-ins and seats of the event">📊 Status</a>
                                    <a href="/admin/events/${event.id()}" class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300">✎ Edit</a>
                                    @if(org.montrealjug.billetterie.security.CurrentUser.isAdmin())
                                    <button onclick="deleteEvent(this, ${event.id()})"
                                            class="inline-flex items-center gap-1 bg-white border border-red-300 text-red-600 px-2.5 py-1 rounded hover:bg-red-50 focus:outline-none focus:ring focus:ring-red-300">
                                        🗑 Delete
                                    </button>
                                    @endif
                                </div>
                            </div>
                        </div>
                        @else
                        <%-- the volunteers: the workshops of the event, who helps where and their feedback (read only):
                             the workshop leads and above --%>
                        @if(org.montrealjug.billetterie.security.CurrentUser.isWorkshopLead())
                        <div class="flex flex-wrap gap-1.5 text-sm">
                            <a href="/admin/volunteer-space/workshops"
                               class="inline-flex items-center gap-1 bg-white border border-gray-300 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-50 hover:border-gray-400 focus:outline-none focus:ring focus:ring-blue-300"
                               title="The volunteers of each workshop and their feedback">
                                👥 Workshops
                            </a>
                        </div>
                        @endif
                        @endif
                    </div>

                    <%-- the (long) event description is rarely needed here: collapsed by default --%>
                    <details class="mt-1 text-sm">
                        <summary class="cursor-pointer text-xs text-blue-600 select-none">Description</summary>
                        <div class="mt-1">$unsafe{event.description()}</div>
                        @if(!volunteerView)<p class="text-gray-500 text-xs mt-1">${event.imagePath()}</p>@endif
                    </details>

                    <!-- Activities board: search, morning/afternoon tabs, cards grouped by start time -->
                    <div class="mt-3" data-event-board data-default-tab="${morningCount > 0 || afternoonCount == 0 ? "morning" : "afternoon"}">

                        <!-- Search: filters activities and participants on child / booker name or email -->
                        <input type="search" data-search
                               placeholder="${volunteerView ? "Search a child or a parent (name)…" : "Search a child or a booker (name, email)…"}"
                               aria-label="Search participants"
                               class="w-full bg-white border border-gray-300 rounded px-3 py-2 text-sm focus:outline-none focus:ring focus:ring-blue-300">

                        <!-- Tabs -->
                        <div class="flex gap-1 mt-3 mb-4 border-b border-gray-300" role="tablist">
                            <button type="button" role="tab" data-tab="morning"
                                    class="px-4 py-2 text-sm border-b-2 border-transparent -mb-px">
                                Morning · <span data-count>${morningCount}</span>
                            </button>
                            <button type="button" role="tab" data-tab="afternoon"
                                    class="px-4 py-2 text-sm border-b-2 border-transparent -mb-px">
                                Afternoon · <span data-count>${afternoonCount}</span>
                            </button>
                            <button type="button" role="tab" data-tab="all"
                                    class="px-4 py-2 text-sm border-b-2 border-transparent -mb-px">
                                All · <span data-count>${event.activities().size()}</span>
                            </button>
                        </div>

                        @if(event.activities().isEmpty())
                            <p class="text-sm text-gray-500">No activities yet.</p>
                        @endif
                        <p class="text-sm text-gray-500 hidden" data-empty>No matching activity in this tab.</p>

                        @for(Map.Entry<LocalTime, List<PresentationActivity>> group : activitiesByTime.entrySet())
                            !{var period = group.getKey().isBefore(LocalTime.NOON) ? "morning" : "afternoon"; }
                            <section class="mb-4" data-time-group data-period="${period}">
                                <h3 class="text-sm font-semibold text-gray-600 mb-2">${group.getKey().format(DateTimeFormatter.ofPattern("H:mm"))}</h3>
                                <div class="grid gap-3 grid-cols-1 md:grid-cols-2 lg:grid-cols-3">
                                    @for(PresentationActivity activity : group.getValue())
                                        !{var regularParticipantsNumber = activity.participants().size(); }
                                        !{var waitingParticipantsNumber = activity.waitingParticipants().size(); }
                                        !{var fillPercent = activity.maxParticipants() == 0 ? 0 : Math.min(100, regularParticipantsNumber * 100 / activity.maxParticipants()); }
                                        !{var isFull = regularParticipantsNumber >= activity.maxParticipants(); }
                                        !{var checkedInNumber = java.util.stream.Stream.concat(activity.participants().stream(), activity.waitingParticipants().stream()).filter(ap -> ap.getCheckInTime() != null).count(); }
                                        <article class="bg-white border border-gray-300 rounded-md p-3 flex flex-col" data-activity-card data-period="${period}">
                                            <div class="flex justify-between items-start gap-2">
                                                <div class="min-w-0">
                                                    <h4 class="text-sm font-semibold text-gray-800">${activity.title()}</h4>
                                                    @if(!volunteerView)<span class="block text-xs text-gray-400 truncate">${activity.imagePath()}</span>@endif
                                                </div>
                                                @if(activity.registrationStatus() == Activity.RegistrationStatus.CLOSED)
                                                    <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-red-100 text-red-800">Full</span>
                                                @elseif(activity.registrationStatus() == Activity.RegistrationStatus.WAITING_LIST)
                                                    <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-orange-100 text-orange-800">Waiting list</span>
                                                @else
                                                    <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-green-100 text-green-800">Open</span>
                                                @endif
                                            </div>
                                            <div class="text-xs text-gray-500 mt-1 line-clamp-2" data-description>$unsafe{activity.description()}</div>
                                            <button type="button" class="self-start text-xs text-blue-600 hover:underline" data-toggle-description hidden>Read more</button>

                                            <div class="h-1.5 bg-gray-200 rounded mt-3">
                                                <div class="h-1.5 rounded ${isFull ? "bg-green-500" : "bg-blue-500"}" style="width: ${fillPercent}%"></div>
                                            </div>
                                            <p class="text-xs text-gray-600 mt-1">
                                                ${regularParticipantsNumber}/${activity.maxParticipants()} seats
                                                · <span class="${waitingParticipantsNumber > 0 ? "text-orange-600" : ""}">${waitingParticipantsNumber}/${activity.maxWaitingQueue()} waiting</span>
                                                · <span class="text-green-700"><span data-checkin-count>${checkedInNumber}</span> checked in</span>
                                            </p>

                                            <details class="mt-2 mb-3 text-sm" data-participants>
                                                <summary class="cursor-pointer text-blue-600 text-xs select-none">
                                                    @if(regularParticipantsNumber + waitingParticipantsNumber == 0)
                                                        No participants yet
                                                    @else
                                                        Show the ${regularParticipantsNumber + waitingParticipantsNumber} participants
                                                    @endif
                                                </summary>
                                                <%-- opening the list makes the card full width (see JS), so the list uses 2 columns --%>
                                                <ul class="mt-2 grid gap-x-8 gap-y-1 md:grid-cols-2" id="participants-list-${activity.id()}">
                                                    @if(regularParticipantsNumber > 0)
                                                        <li class="md:col-span-2 text-xs font-medium text-gray-700" data-seats-header>Seats (${regularParticipantsNumber}/${activity.maxParticipants()}):</li>
                                                    @endif
                                                    @for(ActivityParticipant activityParticipant : activity.participants())
                                                        @template.layouts.participant_row(eventId = event.id(), activityId = activity.id(),
                                                            activityParticipant = activityParticipant, waiting = false, volunteerView = volunteerView, canCheckIn = canCheckIn,
                                                            noteSummary = noteSummaries.getOrDefault(event.id(), Map.of()).get(activityParticipant.getParticipant().getId()),
                                                            blacklisted = blacklistedEmails.contains(activityParticipant.getParticipant().getBooker().getEmail()))
                                                    @endfor
                                                    @if(waitingParticipantsNumber > 0)
                                                        <li class="md:col-span-2 pt-2 text-xs font-medium text-orange-600" data-waiting-header>Waiting list (${waitingParticipantsNumber}/${activity.maxWaitingQueue()}):</li>
                                                    @endif
                                                    @for(ActivityParticipant activityParticipant : activity.waitingParticipants())
                                                        @template.layouts.participant_row(eventId = event.id(), activityId = activity.id(),
                                                            activityParticipant = activityParticipant, waiting = true, volunteerView = volunteerView, canCheckIn = canCheckIn,
                                                            noteSummary = noteSummaries.getOrDefault(event.id(), Map.of()).get(activityParticipant.getParticipant().getId()),
                                                            blacklisted = blacklistedEmails.contains(activityParticipant.getParticipant().getBooker().getEmail()))
                                                    @endfor
                                                    @if(regularParticipantsNumber == 0 && waitingParticipantsNumber == 0)
                                                        <li class="text-xs text-gray-500">No participants yet</li>
                                                    @endif
                                                </ul>
                                            </details>

                                            @if(!volunteerView)
                                            <div class="flex justify-end gap-2 mt-auto pt-2 border-t border-gray-200">
                                                <a href="/admin/events/${event.id()}/activities/${activity.id()}"
                                                   class="bg-blue-500 text-white px-3 py-1 text-xs rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                                                    Edit
                                                </a>
                                                @if(org.montrealjug.billetterie.security.CurrentUser.isAdmin())
                                                <button onclick="deleteActivity(this, ${event.id()}, ${activity.id()})"
                                                        class="bg-red-500 text-white px-3 py-1 text-xs rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                                                    Delete
                                                </button>
                                                @endif
                                            </div>
                                            @endif
                                        </article>
                                    @endfor
                                </div>
                            </section>
                        @endfor
                    </div>

                    <%-- the parents' feedback on the event, folded: a bar to unfold (admins and volunteers; names only) --%>
                    !{var feedbackRows = parentsFeedbacks.getOrDefault(event.id(), List.of()); }
                    <details class="group mt-4 rounded-md border border-gray-200 bg-white" data-parents-feedback>
                        <summary class="flex items-center justify-between gap-2 px-3 py-2 cursor-pointer select-none list-none [&::-webkit-details-marker]:hidden hover:bg-gray-50 rounded-md">
                            <span class="text-sm font-medium text-gray-700">⭐ Parents' feedback
                                <span class="font-normal text-gray-500">
                                    @if(feedbackRows.isEmpty())
                                        · no answer yet
                                    @else
                                        · ${feedbackRows.size()} answer(s) · average <b class="text-yellow-600">${org.montrealjug.billetterie.service.BookerFeedbackService.FeedbackRow.average(feedbackRows)}/5</b>
                                    @endif
                                </span>
                            </span>
                            <span class="text-gray-500 transition-transform duration-200 group-open:rotate-180" aria-hidden="true">▼</span>
                        </summary>
                        <div class="px-3 pb-3 border-t border-gray-200">
                            @if(feedbackRows.isEmpty())
                                <p class="text-sm text-gray-500 pt-2">No answer yet.@if(!volunteerView) « Parents › ✉ Feedback » asks the parents of the children who came.@endif</p>
                            @else
                                <ul class="divide-y divide-gray-100">
                                    @for(var row : feedbackRows)
                                        <li class="py-2 text-sm">
                                            <p class="flex flex-wrap items-center gap-x-2 gap-y-1">
                                                <span class="font-medium">${row.booker().getFirstName()} ${row.booker().getLastName()}</span>
                                                <span class="text-yellow-600" aria-label="${row.feedback().getRating()} out of 5">${"★".repeat(row.feedback().getRating())}${"☆".repeat(5 - row.feedback().getRating())}</span>
                                                <span class="text-xs text-gray-400">${DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(org.montrealjug.billetterie.entity.Event.ZONE).format(row.feedback().getUpdateTime())}</span>
                                            </p>
                                            <p class="mt-1 flex flex-wrap gap-1">
                                                @for(var child : row.children())
                                                    <span class="px-1.5 rounded bg-teal-50 text-teal-800 border border-teal-200 text-xs">👧 ${child.firstName()} · ${child.workshop()}</span>
                                                @endfor
                                            </p>
                                            @if(row.feedback().getComment() != null)
                                                <p class="mt-1 text-gray-700 whitespace-pre-line">${row.feedback().getComment()}</p>
                                            @endif
                                        </li>
                                    @endfor
                                </ul>
                            @endif
                            @if(!volunteerView)
                                <a href="/admin/events/${event.id()}/feedback" class="inline-block mt-1 text-xs text-blue-600 hover:underline">Open on its own page →</a>
                            @endif
                        </div>
                    </details>
                </div>
            </details>
            @endfor
        </div>
    </div>
    @template.layouts.volunteer_note_script()
    <%-- notes popup: a volunteer writes a comment or reports (alert) on a child; an admin reads the notes --%>
    <div id="note-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
        <div class="bg-white rounded-lg shadow-md p-4 md:p-6 w-full max-w-lg max-h-full overflow-y-auto">
            <h2 class="text-lg font-semibold text-gray-800" id="note-title"></h2>
            <ul id="note-list" class="mt-2 space-y-2 text-sm"></ul>
            <div id="note-form" class="mt-2">
                <label class="block text-sm font-medium text-gray-700" for="note-text" id="note-label"></label>
                <textarea id="note-text" rows="4" maxlength="2000"
                          class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300"></textarea>
            </div>
            <p class="text-sm mt-2 hidden" id="note-message"></p>
            <div class="flex justify-end gap-2 mt-4">
                <button type="button" onclick="closeNoteModal()"
                        class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Close</button>
                <button type="button" id="note-send" onclick="sendNote()"
                        class="bg-orange-500 text-white px-3 py-1 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-300">Send</button>
            </div>
        </div>
    </div>

    <%-- email popup: all the participants' parents, the waiting list's parents, or one parent --%>
    <div id="event-email-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
        <div class="bg-white rounded-lg shadow-md p-4 md:p-6 w-full max-w-2xl max-h-full overflow-y-auto">
            <h2 class="text-lg font-semibold text-gray-800" id="event-email-title"></h2>
            <p class="text-sm text-gray-600 mb-3" id="event-email-recipients"></p>
            <label class="block text-sm font-medium text-gray-700" for="event-email-subject">Subject</label>
            <input type="text" id="event-email-subject"
                   class="w-full mb-3 px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
            <label class="block text-sm font-medium text-gray-700" for="event-email-body">Message</label>
            <textarea id="event-email-body" rows="12"
                      class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300"></textarea>
            <p class="text-xs text-gray-500 mt-1" id="event-email-hint"></p>
            <label class="flex items-center gap-2 text-sm mt-2 cursor-pointer select-none" id="event-email-no-shows-row" hidden>
                <input type="checkbox" id="event-email-no-shows" class="h-4 w-4 cursor-pointer" checked>
                <span>Include the bookers registered but who never came (no check-in)</span>
            </label>
            <label class="flex items-center gap-2 text-sm mt-2 cursor-pointer select-none" id="event-email-throttled-row">
                <input type="checkbox" id="event-email-throttled" class="h-4 w-4 cursor-pointer">
                <span>Send gradually (50 emails per minute at most), to stay under the limits of the email provider</span>
            </label>
            <p class="text-sm mt-2 hidden" id="event-email-message"></p>
            <div class="flex justify-end gap-2 mt-4">
                <button type="button" onclick="closeEventEmail()"
                        class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Close</button>
                <button type="button" id="event-email-send" onclick="sendEventEmail()"
                        class="bg-red-500 text-white px-3 py-1 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">Send</button>
            </div>
        </div>
    </div>

    <script>
        // --- emails to the parents -------------------------------------------------------------
        let eventEmail = null;

        function openEventEmail(options) {
            eventEmail = options;
            document.getElementById("event-email-title").textContent = options.title;
            // ② « all bookers »: with or without the ones who registered and never came
            document.getElementById("event-email-no-shows-row").hidden = !options.recipientsFor;
            document.getElementById("event-email-no-shows").checked = true;
            updateEventEmailRecipients();
            document.getElementById("event-email-subject").value = options.subject;
            document.getElementById("event-email-body").value = options.body;
            document.getElementById("event-email-hint").textContent = options.hint;
            // a message to one parent is sent at once; the others can be sent gradually
            document.getElementById("event-email-throttled-row").hidden = options.single === true;
            document.getElementById("event-email-throttled").checked = false;
            document.getElementById("event-email-message").className = "text-sm mt-2 hidden";
            document.getElementById("event-email-send").disabled = options.recipients === 0;
            const modal = document.getElementById("event-email-modal");
            modal.classList.remove("hidden");
            modal.classList.add("flex");
            (options.subject ? document.getElementById("event-email-body") : document.getElementById("event-email-subject")).focus();
        }

        function updateEventEmailRecipients() {
            if (!eventEmail) {
                return; // the window is closed
            }
            document.getElementById("event-email-recipients").textContent = eventEmail.recipientsFor
                ? eventEmail.recipientsFor(document.getElementById("event-email-no-shows").checked)
                : eventEmail.recipientsText;
        }
        document.getElementById("event-email-no-shows").addEventListener("change", updateEventEmailRecipients);

        function closeEventEmail() {
            const modal = document.getElementById("event-email-modal");
            modal.classList.add("hidden");
            modal.classList.remove("flex");
        }

        function showEventEmailMessage(text, isError) {
            const message = document.getElementById("event-email-message");
            message.textContent = text;
            message.className = "text-sm mt-2 " + (isError ? "text-red-600" : "text-green-700");
        }

        async function sendEventEmail() {
            const sendButton = document.getElementById("event-email-send");
            const subject = document.getElementById("event-email-subject").value.trim();
            const body = document.getElementById("event-email-body").value.trim();
            if (!subject || !body) {
                showEventEmailMessage("Subject and message are required.", true);
                return;
            }
            sendButton.disabled = true;
            try {
                const response = await fetch(eventEmail.url, {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify(Object.assign(
                        {
                            subject: subject,
                            body: body,
                            throttled: document.getElementById("event-email-throttled").checked,
                            includeNoShows: document.getElementById("event-email-no-shows").checked,
                        },
                        eventEmail.payload
                    )),
                });
                const result = await response.json().catch(() => ({}));
                if (response.status === 201) {
                    showEventEmailMessage(result.count + " email(s) sent.", false);
                } else {
                    showEventEmailMessage(result.message || "Error while sending the email(s).", true);
                    sendButton.disabled = false;
                }
            } catch (error) {
                console.error("Error sending emails:", error);
                showEventEmailMessage("An error occurred. Please try again.", true);
                sendButton.disabled = false;
            }
        }

        document.querySelectorAll("[data-contact-event]").forEach(button => {
            button.addEventListener("click", () => {
                const eventId = button.dataset.contactEvent;
                const audience = button.dataset.audience;
                const recipients = Number(button.dataset.recipients);
                const defaults = id => document.getElementById("email-default-" + eventId + "-" + audience + "-" + id).value;
                // the sendings of the Bookers and Volunteers pages, on the active event
                const WORKFLOW = {
                    NEVER_SEATED: {
                        title: "① Contact first the bookers who never got a seat",
                        recipientsText: recipients + " parent(s) whose children never got a seat (always on a waiting list, or never registered), the ones who waited first. Send it before ②: ② will skip them."
                            + (Number(button.dataset.contactedFirst) > 0 ? " " + button.dataset.contactedFirst + " parent(s) already contacted for this event are skipped." : ""),
                        url: "/admin/bookers/contactNeverSeatedBookers",
                    },
                    PROMOTION: {
                        title: "② Contact all bookers, but the ones of ①",
                        recipientsFor: includeNoShows => (includeNoShows ? recipients : recipients - Number(button.dataset.noShows))
                            + " parent(s): everyone with a confirmed email, but the blacklisted and the 🔕 unsubscribed ones; the 🚸 bookers without child first. "
                            + (Number(button.dataset.contactedFirst) > 0
                                ? button.dataset.contactedFirst + " parent(s) already contacted with ① are skipped (the same email)."
                                : "① not sent yet: the parents who never got a seat are included."),
                        url: "/admin/bookers/contactAllBookers",
                    },
                    WITHOUT_CHILD: {
                        title: "③ Contact the 🚸 bookers without child",
                        recipientsText: recipients + " parent(s) who left their email since the previous event, but have no child registered to this event (not the blacklisted nor the 🔕 unsubscribed ones).",
                        url: "/admin/bookers/sendNoParticipantReminderEmail",
                    },
                    LAST_REMINDER: {
                        title: "⑤ Send the last reminder",
                        recipientsText: recipients + " parent(s) with children registered to this event, with their list of children and their QR code. Send it the day before.",
                        url: "/admin/bookers/sendReminderEmail",
                    },
                    VOLUNTEERS_ALL: {
                        title: "① Contact all volunteers",
                        recipientsText: recipients + " volunteer(s) with an email, each with their personal page (morning / afternoon, workshop, meal).",
                        url: "/admin/volunteers/send-email",
                        payload: { audience: "ALL" },
                    },
                    VOLUNTEERS_CHECKED_IN: {
                        title: "② Contact the checked-in volunteers",
                        recipientsText: recipients + " volunteer(s) checked in to this event.",
                        url: "/admin/volunteers/send-email",
                        payload: { audience: "CHECKED_IN" },
                    },
                };
                if (WORKFLOW[audience]) {
                    openEventEmail(Object.assign(
                        {
                            recipients: recipients,
                            subject: defaults("subject"),
                            body: defaults("body"),
                            hint: "Ready to send. {firstName}, {link}... are replaced for each person; [Text]({link}) is a button. Default texts: Emails page.",
                            payload: {},
                        },
                        WORKFLOW[audience]
                    ));
                    return;
                }
                if (audience === "FEEDBACK") {
                    openEventEmail({
                        title: "③ Ask the volunteers for their feedback",
                        recipientsText: recipients + " volunteer(s) coming or checked in, one email each (with a button to the feedback form).",
                        recipients: recipients,
                        subject: defaults("subject"),
                        body: defaults("body"),
                        hint: "Ready to send. The volunteers sign in to give a rating and a comment. Default texts: Emails page.",
                        url: "/admin/events/" + eventId + "/send-volunteer-feedback",
                        payload: {},
                    });
                    return;
                }
                if (audience === "ATTENDANCE") {
                    openEventEmail({
                        title: "④ Ask the parents to confirm the presence",
                        recipientsText: recipients + " parent(s) of seated children not confirmed yet, one email each (with a button to confirm). Send it 3 days before the event.",
                        recipients: recipients,
                        subject: defaults("subject"),
                        body: defaults("body"),
                        hint: "Ready to send. {link} is the parent's own confirmation page; [Text]({link}) is a button. A confirmed child gets a green ✓ next to their name. Default texts: Emails page.",
                        url: "/admin/events/" + eventId + "/send-email",
                        payload: { audience: audience },
                    });
                    return;
                }
                if (audience === "CHECKED_IN") {
                    openEventEmail({
                        title: "⑥ Ask the parents for their feedback",
                        recipientsText: recipients + " parent(s) of children who came (checked in), blacklisted ones excluded, one email each (with a button to the feedback form).",
                        recipients: recipients,
                        subject: defaults("subject"),
                        body: defaults("body"),
                        hint: "Ready to send. {link} is the parent's own feedback form; [Text]({link}) is a button. Answers: the ⭐ bar under the event. Default texts: Emails page.",
                        url: "/admin/events/" + eventId + "/send-email",
                        payload: { audience: audience },
                    });
                    return;
                }
                openEventEmail({
                    title: audience === "PARTICIPANTS" ? "Contact the participants' parents" : "Contact the waiting list's parents",
                    recipientsText: recipients + " parent(s), one email each (with the link to manage their booking).",
                    recipients: recipients,
                    subject: defaults("subject"),
                    body: defaults("body"),
                    hint: "Ready to send. {firstName}, {link}... are replaced for each parent; [Text]({link}) is a button. Default texts: Emails page.",
                    url: "/admin/events/" + eventId + "/send-email",
                    payload: { audience: audience },
                });
            });
        });

        document.querySelectorAll("[data-email-booker]").forEach(button => {
            button.addEventListener("click", () => {
                openEventEmail({
                    title: "Email " + button.dataset.bookerName,
                    recipientsText: button.dataset.emailBooker + " — parent of " + button.dataset.child,
                    recipients: 1,
                    subject: "",
                    body: "",
                    hint: "Free message, sent as written.",
                    single: true,
                    url: "/admin/events/" + button.dataset.eventId + "/email-booker",
                    payload: { bookerEmail: button.dataset.emailBooker },
                });
            });
        });

        // --- notes on a child: written by the volunteers, read (and alerts handled) by the admins ----
        let noteContext = null;

        function openNoteModal(context) {
            noteContext = context;
            document.getElementById("note-title").textContent = context.title;
            document.getElementById("note-form").hidden = !context.writable;
            document.getElementById("note-send").hidden = !context.writable;
            document.getElementById("note-label").textContent = context.alert
                ? "What should the admins know? They will see an alert ⚠️."
                : "Your comment";
            document.getElementById("note-text").value = "";
            document.getElementById("note-list").replaceChildren();
            document.getElementById("note-message").className = "text-sm mt-2 hidden";
            document.getElementById("note-send").disabled = false;
            const modal = document.getElementById("note-modal");
            modal.classList.remove("hidden");
            modal.classList.add("flex");
            if (context.writable) document.getElementById("note-text").focus();
        }

        function closeNoteModal() {
            const modal = document.getElementById("note-modal");
            modal.classList.add("hidden");
            modal.classList.remove("flex");
            // an alert was handled: refresh the ⚠️ badges
            if (noteContext && noteContext.reloadOnClose) window.location.reload();
        }

        function showNoteMessage(text, isError) {
            const message = document.getElementById("note-message");
            message.textContent = text;
            message.className = "text-sm mt-2 " + (isError ? "text-red-600" : "text-green-700");
        }

        async function sendNote() {
            const text = document.getElementById("note-text").value.trim();
            if (!text) {
                showNoteMessage("Write something first.", true);
                return;
            }
            const sendButton = document.getElementById("note-send");
            sendButton.disabled = true;
            try {
                const response = await fetch("/admin/volunteer-space/notes", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ participantId: noteContext.participantId, text: text, alert: noteContext.alert }),
                });
                const result = await response.json().catch(() => ({}));
                if (response.status === 201) {
                    showNoteMessage(noteContext.alert ? "Reported to the admins." : "Comment saved.", false);
                    document.getElementById("note-text").value = "";
                    sendButton.disabled = false;
                } else {
                    showNoteMessage(result.message || "The note could not be saved.", true);
                    sendButton.disabled = false;
                }
            } catch (error) {
                console.error("Error while saving the note:", error);
                showNoteMessage("An error occurred. Please try again.", true);
                sendButton.disabled = false;
            }
        }

        // volunteers: comment on / report a child
        document.querySelectorAll("[data-note-participant]").forEach(button => {
            button.addEventListener("click", () => {
                const alert = button.dataset.alert === "true";
                openNoteModal({
                    title: (alert ? "⚠️ Report about " : "💬 Comment about ") + button.dataset.child,
                    participantId: Number(button.dataset.noteParticipant),
                    alert: alert,
                    writable: true,
                });
            });
        });

        // admins: read the notes of a child and handle the alerts (see the volunteer_note_script layout)
        document.querySelectorAll("[data-notes-participant]").forEach(button => {
            button.addEventListener("click", async () => {
                openNoteModal({ title: "Notes about " + button.dataset.child, writable: false });
                const response = await fetch("/admin/participants/" + button.dataset.notesParticipant + "/notes");
                const notes = response.ok ? await response.json() : [];
                document.getElementById("note-list").replaceChildren(
                    ...notes.map(note => renderVolunteerNote(note, () => { noteContext.reloadOnClose = true; }))
                );
                if (!notes.length) showNoteMessage("No note.", false);
            });
        });

        // --- activities board: tabs + search -------------------------------------------------
        function normalizeText(text) {
            // case and accent insensitive ("lea" matches "Léa")
            return (text || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
        }

        function initEventBoard(board) {
            const input = board.querySelector("[data-search]");
            const tabs = board.querySelectorAll("[data-tab]");
            const cards = board.querySelectorAll("[data-activity-card]");
            const emptyMessage = board.querySelector("[data-empty]");
            let selectedTab = board.dataset.defaultTab;

            function render() {
                const query = normalizeText(input.value);
                // while searching, look in every period; the tab counters show where the matches are
                const activeTab = query ? "all" : selectedTab;
                const counts = { morning: 0, afternoon: 0, all: 0 };

                cards.forEach(card => {
                    const participantsDetails = card.querySelector("[data-participants]");
                    const rows = card.querySelectorAll("[data-participant]");
                    let matches = true;
                    if (query) {
                        let hits = 0;
                        rows.forEach(row => {
                            const hit = normalizeText(row.dataset.participant).includes(query);
                            row.classList.toggle("hidden", !hit);
                            if (hit) hits++;
                        });
                        // hide a section header when none of its rows matches (waiting rows are the orange ones)
                        const visibleRows = [...rows].filter(row => !row.classList.contains("hidden"));
                        const seatsHeader = card.querySelector("[data-seats-header]");
                        if (seatsHeader) {
                            seatsHeader.classList.toggle("hidden", !visibleRows.some(row => !row.classList.contains("text-orange-600")));
                        }
                        const waitingHeader = card.querySelector("[data-waiting-header]");
                        if (waitingHeader) {
                            waitingHeader.classList.toggle("hidden", !visibleRows.some(row => row.classList.contains("text-orange-600")));
                        }
                        matches = hits > 0;
                        if (matches && !participantsDetails.open) {
                            participantsDetails.open = true;
                            participantsDetails.dataset.openedBySearch = "true";
                        }
                    } else {
                        card.querySelectorAll("[data-participant], [data-seats-header], [data-waiting-header]").forEach(row => row.classList.remove("hidden"));
                        if (participantsDetails.dataset.openedBySearch) {
                            participantsDetails.open = false;
                            delete participantsDetails.dataset.openedBySearch;
                        }
                    }
                    if (matches) {
                        counts[card.dataset.period]++;
                        counts.all++;
                    }
                    const inTab = activeTab === "all" || card.dataset.period === activeTab;
                    card.classList.toggle("hidden", !(matches && inTab));
                });

                board.querySelectorAll("[data-time-group]").forEach(group => {
                    group.classList.toggle("hidden", !group.querySelector("[data-activity-card]:not(.hidden)"));
                });

                tabs.forEach(tab => {
                    const isActive = tab.dataset.tab === activeTab;
                    tab.setAttribute("aria-selected", isActive);
                    tab.classList.toggle("border-blue-500", isActive);
                    tab.classList.toggle("font-semibold", isActive);
                    tab.classList.toggle("border-transparent", !isActive);
                    tab.classList.toggle("text-gray-500", !isActive);
                    tab.querySelector("[data-count]").textContent = counts[tab.dataset.tab];
                });

                const nothingVisible = cards.length > 0 && !board.querySelector("[data-activity-card]:not(.hidden)");
                emptyMessage.textContent = query ? "No participant matches this search." : "No activity in this tab.";
                emptyMessage.classList.toggle("hidden", !nothingVisible);
            }

            // an opened participant list takes the full width, on top of its time group; other cards flow below
            board.querySelectorAll("[data-participants]").forEach(participantsDetails => {
                participantsDetails.addEventListener("toggle", () => {
                    const card = participantsDetails.closest("[data-activity-card]");
                    const isOpen = participantsDetails.open;
                    card.classList.toggle("col-span-full", isOpen);
                    card.classList.toggle("order-first", isOpen);
                });
            });

            tabs.forEach(tab => tab.addEventListener("click", () => {
                selectedTab = tab.dataset.tab;
                input.value = "";
                render();
            }));
            input.addEventListener("input", render);
            render();
        }

        document.querySelectorAll("[data-event-board]").forEach(initEventBoard);

        // --- check-in, same endpoint as the booker check-in page --------------------------------
        document.querySelectorAll("[data-checkin]").forEach(checkbox => {
            checkbox.addEventListener("change", async () => {
                const checked = checkbox.checked;
                // undoing a check-in is asked first: a tap by mistake changes nothing
                if (!checked) {
                    checkbox.checked = true;
                    if (!(await confirmUndoCheckIn(checkbox.dataset.childName))) return;
                    checkbox.checked = false;
                }
                checkbox.disabled = true;
                try {
                    // the volunteer space (moderators) has its own endpoint, limited to the event of the day
                    const response = await fetch("${volunteerView ? "/admin/volunteer-space/checkin" : "/admin/bookings/checkin"}", {
                        method: "PUT",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({
                            activityId: Number(checkbox.dataset.activityId),
                            participantId: Number(checkbox.dataset.participantId),
                            checked: checked,
                        }),
                    });
                    if (!response.ok) throw new Error("HTTP " + response.status);
                    checkbox.closest("[data-participant]").querySelector("[data-checkin-badge]").hidden = !checked;
                    const counter = checkbox.closest("[data-activity-card]").querySelector("[data-checkin-count]");
                    counter.textContent = Number(counter.textContent) + (checked ? 1 : -1);
                } catch (error) {
                    console.error("Error during check-in:", error);
                    checkbox.checked = !checked;
                    alert("The check-in could not be saved. Please try again.");
                } finally {
                    checkbox.disabled = false;
                }
            });
        });

        // --- long descriptions: clamped by default, expandable on demand ----------------------
        const descriptionToggles = document.querySelectorAll("[data-toggle-description]");
        descriptionToggles.forEach(button => {
            const description = button.previousElementSibling;
            button.addEventListener("click", () => {
                const expanded = description.classList.toggle("line-clamp-2") === false;
                button.textContent = expanded ? "Show less" : "Read more";
            });
        });

        // show "Read more" only when the text is actually truncated; elements not rendered yet
        // (other tab, collapsed event) measure 0 and are checked again once they become visible
        function refreshDescriptionToggles() {
            descriptionToggles.forEach(button => {
                const description = button.previousElementSibling;
                if (description.clientHeight === 0 || !description.classList.contains("line-clamp-2")) return;
                button.hidden = description.scrollHeight <= description.clientHeight + 1;
            });
        }
        refreshDescriptionToggles();
        document.addEventListener("toggle", refreshDescriptionToggles, true);
        document.querySelectorAll("[data-tab], [data-search]").forEach(element => {
            element.addEventListener(element.matches("[data-search]") ? "input" : "click", refreshDescriptionToggles);
        });
        window.addEventListener("resize", refreshDescriptionToggles);

        // --- delete actions --------------------------------------------------------------------
        async function deleteEvent(button, eventId) {
            // Confirm the action with the user
            if (confirm("Are you sure you want to delete this event?")) {
                try {
                    // Send DELETE request to the server
                    @raw
                    const response = await fetch(`/admin/events/${eventId}`, {
                        method: 'DELETE',
                        headers: {
                            'Content-Type': 'application/json',
                        },
                    });
                    @endraw
                    // Check if the deletion was successful
                    if (response.ok) {
                        alert("Event deleted successfully!");
                        button.closest("details").remove();
                    } else {
                        // Handle server error
                        const errorData = await response.json();
                        @raw
                        alert(`Failed to delete event: ${errorData.message || response.statusText}`);
                        @endraw
                    }
                } catch (error) {
                    // Handle network errors
                    console.error("Error deleting event:", error);
                    alert("An error occurred while deleting the event. Please try again.");
                }
            }
        }

        async function deleteActivity(button, eventId, activityId) {
            // Confirm the action with the user
            if (confirm("Are you sure you want to delete this activity?")) {
                try {
                    // Send DELETE request to the server
                    @raw
                    const response = await fetch(`/admin/events/${eventId}/activities/${activityId}`, {
                        method: 'DELETE',
                        headers: {
                            'Content-Type': 'application/json',
                        },
                    });
                    @endraw

                    // Check if the deletion was successful
                    if (response.ok) {
                        alert("Activity deleted successfully!");
                        // reload so that counters, tabs and time groups stay consistent
                        window.location.reload();
                    } else {
                        // Handle server error
                        const errorData = await response.json();
                        @raw
                        alert(`Failed to delete activity: ${errorData.message || response.statusText}`);
                        @endraw
                    }
                } catch (error) {
                    // Handle network errors
                    console.error("Error deleting activity:", error);
                    alert("An error occurred while deleting the activity. Please try again.");
                }
            }
        }

        async function deleteParticipant(participantId) {
            if (confirm("Are you sure you want to delete this participant?")) {
                try {
                    // Get the activity ID from the data attribute
                    const activityId = event.target.getAttribute('data-activity-id');

                    // Send DELETE request to the server
                    @raw
                    const response = await fetch(`/admin/activities/${activityId}/participants/${participantId}`, {
                        method: 'DELETE',
                        headers: {
                            'Content-Type': 'application/json',
                        },
                    });
                    @endraw


                    if (response.ok) {
                        alert("Participant deleted successfully!");
                        // Reload the page to show updated data
                        window.location.reload();
                    } else {
                        @raw
                        const errorData = await response.json();
                        alert(`Failed to delete participant: ${errorData.message || response.statusText}`);
                        @endraw

                    }
                } catch (error) {
                    console.error("Error deleting participant:", error);
                    alert("An error occurred while deleting the participant. Please try again.");
                }
            }
        }

    </script>
    @template.layouts.undo_checkin_dialog()
`)
