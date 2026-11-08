@import java.time.LocalTime
@import java.time.format.DateTimeFormatter
@import java.util.List
@import gg.jte.support.ForSupport
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.ui.EventVolunteersController.Feedback
@import org.montrealjug.billetterie.ui.EventVolunteersController.WorkshopStaffing

@param Event event
@param List<WorkshopStaffing> staffings
@param List<Volunteer> withoutWorkshop
@param int comingCount
@param long noAnswerCount
@param List<Feedback> feedbacks
@param String averageRating = null

!{var time = DateTimeFormatter.ofPattern("H:mm"); }
!{var missingTotal = staffings.stream().mapToInt(WorkshopStaffing::missing).sum(); }

@template.layouts.admin_layout(title = "Volunteers per workshop", content = @`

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
            <a href="/admin/events" class="text-sm text-blue-600 hover:underline">&larr; Back to events</a>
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
                                <p class="text-xs text-orange-700 mt-1">Unknown workshop type: choose it in the activity's Edit.</p>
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
                                    <li>👤 ${volunteer.getFullName()}</li>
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
                <p class="text-xs text-gray-600 mb-1">Choose their workshop on the Volunteers page (or their default workshop in Edit).</p>
                <p class="text-sm text-gray-800">
                    @for(var entry : ForSupport.of(withoutWorkshop))
                        ${entry.get().getFullName()}@if(!entry.isLast()), @endif
                    @endfor
                </p>
            </section>
        @endif

        <section class="mt-6">
            <h3 class="text-sm font-semibold text-gray-700">
                Feedback @if(averageRating != null)<span class="font-normal text-gray-600">— average ${averageRating}/5 (${feedbacks.size()})</span>@endif
            </h3>
            @if(feedbacks.isEmpty())
                <p class="text-sm text-gray-500">No feedback yet. Use « ✉ Volunteers' feedback » on the Events page to ask the volunteers.</p>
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
`)
