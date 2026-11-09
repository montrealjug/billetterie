@import java.time.LocalTime
@import java.time.format.DateTimeFormatter
@import java.util.List
@import java.util.Set
@import gg.jte.support.ForSupport
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.entity.VolunteerParticipation
@import org.montrealjug.billetterie.entity.WorkshopType
@import org.montrealjug.billetterie.ui.EventVolunteersController.Feedback
@import org.montrealjug.billetterie.ui.EventVolunteersController.WorkshopStaffing

@param Event event
@param List<WorkshopStaffing> staffings
@param List<Volunteer> withoutWorkshop
@param List<VolunteerParticipation> assignments = List.of()
@param Set<Long> movedIds = Set.of()
@param int comingCount
@param long noAnswerCount
@param List<Feedback> feedbacks
@param String averageRating = null
<%-- the volunteer space: read only (no change of workshop, no admin hint) --%>
@param boolean volunteerView = false

!{var time = DateTimeFormatter.ofPattern("H:mm"); }
!{var missingTotal = staffings.stream().mapToInt(WorkshopStaffing::missing).sum(); }

@template.layouts.admin_layout(title = "Volunteers per workshop", volunteerSpace = volunteerView, content = @`

<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">
        <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
            <div>
                <h2 class="text-lg font-semibold text-gray-700">${event.getTitle()}</h2>
                <p class="text-sm text-gray-600">
                    ${comingCount} volunteer(s) coming · ${noAnswerCount} without answer ·
                    @if(missingTotal == 0)
                        <span class="text-green-700 font-semibold">✓ every workshop has its minimum</span>
                    @else
                        <span class="text-red-700 font-semibold">${missingTotal} volunteer(s) missing</span>
                    @endif
                </p>
            </div>
            @if(volunteerView)
                <a href="/admin/volunteer-space" class="text-sm text-blue-600 hover:underline">&larr; Back to the event of the day</a>
            @else
                <a href="/admin/events" class="text-sm text-blue-600 hover:underline">&larr; Back to events</a>
            @endif
        </div>

        <%-- one card per workshop, morning then afternoon --%>
        @for(var period : List.of("morning", "afternoon"))
            !{var periodStaffings = staffings.stream().filter(s -> s.activity().getStartTime() != null && s.activity().getStartTime().toLocalTime().isBefore(LocalTime.NOON) == period.equals("morning")).toList(); }
            @if(!periodStaffings.isEmpty())
                <h3 class="text-sm font-semibold text-gray-600 uppercase mt-4 mb-2">${period.equals("morning") ? "☀️ Morning" : "🌇 Afternoon"}</h3>
                <div class="grid gap-3 grid-cols-1 sm:grid-cols-2 lg:grid-cols-4">
                    @for(WorkshopStaffing staffing : periodStaffings)
                        !{var count = staffing.volunteers().size(); }
                        !{var percent = staffing.minimum() == 0 ? 100 : Math.min(100, count * 100 / staffing.minimum()); }
                        <article class="border-2 rounded-lg p-3 ${staffing.isStaffed() ? "border-green-300 bg-green-50" : "border-red-300 bg-red-50"}">
                            <p class="text-xs text-gray-500">${staffing.activity().getStartTime().toLocalTime().format(time)}</p>
                            <h4 class="text-sm font-semibold text-gray-800">${staffing.type() != null ? staffing.type().label() : staffing.activity().getTitle()}</h4>
                            @if(staffing.type() == null)
                                @if(!volunteerView)<p class="text-xs text-orange-700 mt-1">Unknown workshop type: choose it in the activity's Edit.</p>@endif
                            @endif
                            <div class="flex items-baseline justify-between mt-2">
                                <span class="text-2xl font-bold tabular-nums ${staffing.isStaffed() ? "text-green-700" : "text-red-700"}">${count}<span class="text-sm font-normal text-gray-500"> / ${staffing.minimum()} min</span></span>
                                @if(staffing.isStaffed())
                                    <span class="text-xs font-semibold px-2 py-0.5 rounded bg-green-100 text-green-800">✓ OK</span>
                                @else
                                    <span class="text-xs font-semibold px-2 py-0.5 rounded bg-red-100 text-red-800">missing ${staffing.missing()}</span>
                                @endif
                            </div>
                            <div class="h-1.5 bg-white rounded mt-1">
                                <div class="h-1.5 rounded ${staffing.isStaffed() ? "bg-green-500" : "bg-red-500"}" style="width: ${percent}%"></div>
                            </div>
                            <ul class="mt-2 text-xs text-gray-700 space-y-0.5">
                                @for(Volunteer volunteer : staffing.volunteers())
                                    <li>👤 ${volunteer.getFullName()}@if(movedIds.contains(volunteer.getId()))
                                        <span class="ml-1 px-1 rounded bg-blue-50 text-blue-700 border border-blue-200" title="Moved here for this event; default workshop: ${volunteer.getDefaultWorkshopType() != null ? volunteer.getDefaultWorkshopType().label() : "none"}">↪ this event</span>@endif</li>
                                @endfor
                                @if(staffing.volunteers().isEmpty())
                                    <li class="text-gray-400 italic">No volunteer yet</li>
                                @endif
                            </ul>
                        </article>
                    @endfor
                </div>
            @endif
        @endfor

        @if(!withoutWorkshop.isEmpty())
            <section class="mt-6 p-3 rounded bg-yellow-50 border border-yellow-200">
                <h3 class="text-sm font-semibold text-yellow-900">Coming without workshop (${withoutWorkshop.size()})</h3>
                @if(!volunteerView)<p class="text-xs text-gray-600 mb-1">Choose their workshop for this event below (unfold « Workshop of each volunteer »), or their default workshop on the Volunteers page.</p>@endif
                <p class="text-sm text-gray-800">
                    @for(var entry : ForSupport.of(withoutWorkshop))
                        ${entry.get().getFullName()}@if(!entry.isLast()), @endif
                    @endfor
                </p>
            </section>
        @endif

        @if(!volunteerView && !assignments.isEmpty())
            <%-- the workshop of each volunteer for this event: the default one, unless an admin moves them --%>
            <%-- folded: unfolded when needed (and again after a change, which reloads the page) --%>
            <details class="group mt-6 rounded-md border border-gray-200 bg-white" id="assignments">
                <summary class="flex items-center justify-between gap-2 px-3 py-2 cursor-pointer select-none list-none [&::-webkit-details-marker]:hidden hover:bg-gray-50 rounded-md">
                    <span class="text-sm font-semibold text-gray-700">Workshop of each volunteer at this event
                        <span class="font-normal text-gray-500">· ${assignments.size()} volunteer(s)@if(!movedIds.isEmpty()) · <span class="text-blue-700">${movedIds.size()} moved for this event</span>@endif</span>
                    </span>
                    <span class="text-gray-500 transition-transform duration-200 group-open:rotate-180" aria-hidden="true">▼</span>
                </summary>
                <div class="px-3 pb-2 border-t border-gray-200">
                <p class="text-xs text-gray-600 my-2">A change here is for this event only: the default workshop of the volunteer (Volunteers page) stays the same. Their feedback goes with the workshop where they were.</p>
                <ul class="divide-y divide-gray-200 border-t border-gray-200">
                    @for(VolunteerParticipation assignment : assignments)
                        !{var volunteer = assignment.getVolunteer(); }
                        !{var defaultType = volunteer.getDefaultWorkshopType(); }
                        !{var moved = movedIds.contains(volunteer.getId()); }
                        <li class="flex flex-col sm:flex-row sm:items-center gap-1 sm:gap-3 py-1.5 text-sm">
                            <span class="sm:w-56 shrink-0 font-medium">${volunteer.getFullName()}</span>
                            <select data-event-workshop="${volunteer.getId()}" aria-label="Workshop of ${volunteer.getFullName()} at this event"
                                    class="max-w-full sm:w-80 text-sm border rounded px-1 py-0.5 ${moved ? "border-blue-300 bg-blue-50 text-blue-800" : "border-gray-300"}">
                                <option value="" selected="${assignment.getWorkshopType() == null || !moved}">👥 ${defaultType != null ? "Default: " + defaultType.label() : "No default workshop"}</option>
                                @for(WorkshopType type : WorkshopType.values())
                                    @if(type != defaultType)
                                        <option value="${type.name()}" selected="${moved && type == assignment.getWorkshopType()}">↪ ${type.label()}</option>
                                    @endif
                                @endfor
                            </select>
                            @if(moved)
                                <span class="text-xs text-blue-700">moved for this event</span>
                            @endif
                        </li>
                    @endfor
                </ul>
                </div>
            </details>
        @endif

        <section class="mt-6">
            <h3 class="text-sm font-semibold text-gray-700">
                Feedback @if(averageRating != null)<span class="font-normal text-gray-600">— average ${averageRating}/5 (${feedbacks.size()})</span>@endif
            </h3>
            @if(feedbacks.isEmpty())
                <p class="text-sm text-gray-500">No feedback yet.@if(!volunteerView) Use « Volunteers › ✉ Feedback » on the Events page to ask the volunteers.@endif</p>
            @else
                <ul class="divide-y divide-gray-200 mt-2">
                    @for(Feedback feedback : feedbacks)
                        <li class="py-2 text-sm">
                            <p><span class="font-medium">${feedback.volunteer().getFullName()}</span>
                                @if(feedback.workshop() != null)
                                    <span class="ml-1 px-1.5 rounded bg-teal-50 text-teal-800 border border-teal-200 text-xs" title="Workshop">👥 ${feedback.workshop().label()}</span>
                                @else
                                    <span class="ml-1 text-xs text-gray-400">no workshop</span>
                                @endif
                                <span class="text-yellow-600" aria-label="${feedback.rating()} out of 5">${"★".repeat(feedback.rating())}${"☆".repeat(5 - feedback.rating())}</span></p>
                            @if(feedback.comment() != null)
                                <p class="text-gray-700 whitespace-pre-line">${feedback.comment()}</p>
                            @endif
                        </li>
                    @endfor
                </ul>
            @endif
        </section>
    </div>
</div>

@if(!volunteerView)
<script>
    // folded by default; unfolded again only right after a change (the page reloads once), not on later visits
    const REOPEN = "billetterie.assignments.reopen";
    try {
        if (sessionStorage.getItem(REOPEN)) {
            sessionStorage.removeItem(REOPEN);
            const section = document.getElementById("assignments");
            section?.setAttribute("open", "");
            section?.scrollIntoView({ block: "start" });
        }
    } catch (e) { /* no storage: stays folded */ }
    if (location.hash === "#assignments") {
        history.replaceState(null, "", location.pathname + location.search);
    }
    // the workshop of a volunteer for this event only; the cards above are counted again
    document.querySelectorAll("[data-event-workshop]").forEach(select => {
        let previous = select.value;
        select.addEventListener("change", async () => {
            select.disabled = true;
            try {
                const response = await fetch("/admin/events/${event.getId()}/volunteers/" + select.dataset.eventWorkshop + "/workshop", {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ workshopType: select.value === "" ? null : select.value }),
                });
                if (!response.ok) throw new Error("HTTP " + response.status);
                try { sessionStorage.setItem(REOPEN, "1"); } catch (e) { /* stays folded after the reload */ }
                location.reload();
            } catch (error) {
                console.error("Error while saving the workshop:", error);
                select.value = previous;
                select.disabled = false;
                alert("The workshop could not be saved. Please try again.");
            }
        });
    });
</script>
@endif
`)
