@import java.time.format.DateTimeFormatter
@import java.util.List
@import java.util.Map
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.ui.DataController.EventStats
@import org.montrealjug.billetterie.ui.DataController.Kpis
@import org.montrealjug.billetterie.ui.DataController.WorkshopStats

@param List<Integer> years
@param List<Event> events
@param Integer selectedYear = null
@param Long selectedEvent = null
@param List<EventStats> stats
@param Kpis kpis
@param Map<Integer, Long> ages
@param Event latest = null
@param List<WorkshopStats> workshops
@param org.montrealjug.billetterie.ui.ExpenseStats expenses

!{var shortDate = DateTimeFormatter.ofPattern("MM/yy"); }
!{var fullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy"); }
!{var maxChildren = Math.max(1, stats.stream().mapToInt(s -> s.seats()).max().orElse(1)); }
!{var maxAge = Math.max(1L, ages.values().stream().mapToLong(Long::longValue).max().orElse(1L)); }

@template.layouts.admin_layout(title = "Data", content = @`

<%-- minimal charts: thin marks, 4px rounded data-ends, 2px surface gaps, recessive axes, hover tooltips --%>
<style>
    .viz { --surface: #ffffff; --series-1: #2a78d6; --series-2: #eb6834; --neutral: #d4d4d0; --grid: #ececea; }
    .viz .col-bar > * + * { margin-top: 2px; }
    .viz .bar-end { border-radius: 4px 4px 0 0; }
    .viz [data-tip] { cursor: default; }
</style>

<div class="viz flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">

        <%-- filters: one row above the charts --%>
        <%-- filters: all events, a year, or one event --%>
        !{var allSelected = selectedYear == null && selectedEvent == null; }
        <div class="flex flex-wrap items-center gap-2 mb-5 text-sm">
            <a href="/admin/data"
               class="px-3 py-1 rounded-full border ${allSelected ? "bg-gray-900 text-white border-gray-900" : "border-gray-300 hover:bg-gray-50"}">All</a>
            @for(Integer y : years)
                <a href="/admin/data?year=${y}"
                   class="px-3 py-1 rounded-full border tabular-nums ${y.equals(selectedYear) ? "bg-gray-900 text-white border-gray-900" : "border-gray-300 hover:bg-gray-50"}">${y}</a>
            @endfor
            <form method="GET" action="/admin/data">
                <select name="event" onchange="this.form.submit()" aria-label="One event"
                        class="border rounded-full px-3 py-1 ${selectedEvent != null ? "bg-gray-900 text-white border-gray-900" : "border-gray-300"}">
                    <option value="" selected="${selectedEvent == null}">One event…</option>
                    @for(Event e : events)
                        <option value="${e.getId()}" selected="${selectedEvent != null && selectedEvent == e.getId()}">${e.getDate().format(fullDate)} · ${e.getTitle()}</option>
                    @endfor
                </select>
                <noscript><button type="submit" class="underline">Apply</button></noscript>
            </form>
        </div>

        @if(stats.isEmpty())
            <p class="text-gray-500">No event for this filter.</p>
        @else

        <%-- headline numbers --%>
        <div class="grid grid-cols-2 md:grid-cols-4 gap-3 mb-6">
            <div class="bg-gray-50 rounded-lg p-3">
                <p class="text-xs text-gray-500">Children registrations</p>
                <p class="text-2xl font-semibold tabular-nums">${kpis.registrations()}</p>
                <p class="text-xs text-gray-500">${kpis.uniqueChildren()} unique children · ${kpis.events()} events</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-3">
                <p class="text-xs text-gray-500">Families</p>
                <p class="text-2xl font-semibold tabular-nums">${kpis.uniqueFamilies()}</p>
                <p class="text-xs text-gray-500">${kpis.returningPercent() != null ? kpis.returningPercent() + "% returning on average" : "—"}</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-3">
                <p class="text-xs text-gray-500">No-show rate</p>
                <p class="text-2xl font-semibold tabular-nums">${kpis.noShowPercent() != null ? kpis.noShowPercent() + "%" : "—"}</p>
                <p class="text-xs text-gray-500">seated children not checked in (past events)</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-3">
                <p class="text-xs text-gray-500">Volunteer check-ins</p>
                <p class="text-2xl font-semibold tabular-nums">${kpis.volunteerCheckIns()}</p>
                <p class="text-xs text-gray-500">over the period</p>
            </div>
        </div>

        <div class="grid gap-8 lg:grid-cols-2">
            <%-- 1. children per event: checked in / no-show / upcoming (stacked) --%>
            <section>
                <h3 class="text-sm font-semibold text-gray-700">Children per event</h3>
                <div class="flex flex-wrap gap-3 text-xs text-gray-600 mt-1 mb-2">
                    <span class="flex items-center gap-1"><span class="inline-block w-2.5 h-2.5 rounded-sm" style="background: var(--series-1)"></span>Checked in</span>
                    <span class="flex items-center gap-1"><span class="inline-block w-2.5 h-2.5 rounded-sm" style="background: var(--series-2)"></span>No-show</span>
                    <span class="flex items-center gap-1"><span class="inline-block w-2.5 h-2.5 rounded-sm" style="background: var(--neutral)"></span>Registered (upcoming)</span>
                </div>
                <div class="relative h-48 border-b border-gray-300" style="background: repeating-linear-gradient(to top, transparent 0, transparent calc(25% - 1px), var(--grid) calc(25% - 1px), var(--grid) 25%);">
                    <div class="absolute inset-0 flex items-end gap-2 px-1">
                        @for(EventStats s : stats)
                            !{var noShows = s.noShows() == null ? 0 : s.noShows(); }
                            !{var present = Math.min(s.checkedIn(), s.seats()); }
                            <div class="flex-1 h-full flex flex-col justify-end items-center min-w-0"
                                 data-tip="${s.event().getTitle()} (${s.event().getDate().format(fullDate)})&#10;${s.seats()} seated · ${s.checkedIn()} checked in · ${noShows} no-show · ${s.upcoming()} upcoming · ${s.waiting()} waiting">
                                <span class="text-[11px] text-gray-600 tabular-nums">${s.seats()}</span>
                                <div class="col-bar w-full max-w-10 flex flex-col-reverse" style="height: ${s.seats() * 100 / maxChildren}%">
                                    <div style="flex: ${present} 1 0; background: var(--series-1)" class="${noShows == 0 && s.upcoming() == 0 ? "bar-end" : ""}"></div>
                                    @if(noShows > 0)
                                        <div style="flex: ${noShows} 1 0; background: var(--series-2)" class="${s.upcoming() == 0 ? "bar-end" : ""}"></div>
                                    @endif
                                    @if(s.upcoming() > 0)
                                        <div style="flex: ${s.upcoming()} 1 0; background: var(--neutral)" class="bar-end"></div>
                                    @endif
                                </div>
                            </div>
                        @endfor
                    </div>
                </div>
                <div class="flex gap-2 px-1 mt-1">
                    @for(EventStats s : stats)
                        <span class="flex-1 text-center text-[11px] text-gray-500 tabular-nums">${s.event().getDate().format(shortDate)}</span>
                    @endfor
                </div>
            </section>

            <%-- 2. no-show rate per past event --%>
            <section>
                <h3 class="text-sm font-semibold text-gray-700 mb-2">No-show rate per event</h3>
                @template.layouts.rate_bars(stats = stats, kind = "noShow", color = "var(--series-2)")
            </section>

            <%-- 3. returning families per event --%>
            <section>
                <h3 class="text-sm font-semibold text-gray-700 mb-2">Returning families per event</h3>
                @template.layouts.rate_bars(stats = stats, kind = "returning", color = "var(--series-1)")
            </section>

            <%-- 4. age distribution of the unique children --%>
            <section>
                <h3 class="text-sm font-semibold text-gray-700 mb-2">Children by age <span class="font-normal text-gray-500">(unique children)</span></h3>
                <div class="relative h-40 border-b border-gray-300">
                    <div class="absolute inset-0 flex items-end gap-1 px-1">
                        @for(var age : ages.entrySet())
                            <div class="flex-1 h-full flex flex-col justify-end items-center min-w-0"
                                 data-tip="${age.getKey()} years old: ${age.getValue()} children">
                                @if(age.getValue() > 0)
                                    <span class="text-[11px] text-gray-600 tabular-nums">${age.getValue()}</span>
                                @endif
                                <div class="bar-end w-full max-w-8" style="height: ${age.getValue() * 100 / maxAge}%; background: var(--series-1)"></div>
                            </div>
                        @endfor
                    </div>
                </div>
                <div class="flex gap-1 px-1 mt-1">
                    @for(var age : ages.keySet())
                        <span class="flex-1 text-center text-[11px] text-gray-500 tabular-nums">${age}</span>
                    @endfor
                </div>
            </section>

            <%-- 5. workshops of the latest event: fill rate --%>
            @if(latest != null)
                <section class="lg:col-span-2">
                    <h3 class="text-sm font-semibold text-gray-700 mb-2">
                        Workshops fill rate <span class="font-normal text-gray-500">— ${latest.getTitle()} (${latest.getDate().format(fullDate)})</span>
                    </h3>
                    <ul class="space-y-2">
                        @for(WorkshopStats w : workshops)
                            <li data-tip="${w.title()}&#10;${w.seats()}/${w.capacity()} seats · ${w.checkedIn()} checked in · ${w.waiting()} waiting">
                                <div class="flex justify-between gap-3 text-xs">
                                    <span class="truncate text-gray-700">${w.time()} · ${w.title()}</span>
                                    <span class="shrink-0 tabular-nums text-gray-600">${w.seats()}/${w.capacity()} · ${w.fillPercent()}%@if(w.waiting() > 0) · +${w.waiting()} waiting@endif</span>
                                </div>
                                <div class="h-1.5 bg-gray-100 rounded mt-1">
                                    <div class="h-1.5 rounded" style="width: ${Math.min(100, w.fillPercent())}%; background: var(--series-1)"></div>
                                </div>
                            </li>
                        @endfor
                    </ul>
                </section>
            @endif
        </div>

        @endif

        <%-- the volunteers' expenses (shown even without an event): left to review, to reimburse, reimbursed (and by whom) --%>
        <section class="mt-8 border-t border-gray-200 pt-6">
            <h3 class="text-sm font-semibold text-gray-700 mb-3">Volunteers' expenses</h3>
            @if(expenses.isEmpty())
                <p class="text-sm text-gray-500">No expense for this period.</p>
            @else
                <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-6">
                    <div class="rounded bg-gray-50 p-3">
                        <p class="text-xs text-gray-500">To review</p>
                        <p class="text-xl font-semibold tabular-nums">${expenses.toReview().money()}</p>
                        <p class="text-xs text-gray-500">${expenses.toReview().count()} receipt(s)</p>
                    </div>
                    <div class="rounded bg-gray-50 p-3">
                        <p class="text-xs text-gray-500">Approved, to reimburse</p>
                        <p class="text-xl font-semibold tabular-nums" style="color: var(--series-2)">${expenses.toReimburse().money()}</p>
                        <p class="text-xs text-gray-500">${expenses.toReimburse().count()} receipt(s)</p>
                    </div>
                    <div class="rounded bg-gray-50 p-3">
                        <p class="text-xs text-gray-500">Reimbursed</p>
                        <p class="text-xl font-semibold tabular-nums" style="color: var(--series-1)">${expenses.reimbursed().money()}</p>
                        <p class="text-xs text-gray-500">${expenses.reimbursed().count()} receipt(s)</p>
                    </div>
                    <div class="rounded bg-gray-50 p-3">
                        <p class="text-xs text-gray-500">Rejected</p>
                        <p class="text-xl font-semibold tabular-nums">${expenses.rejected()}</p>
                        <p class="text-xs text-gray-500">receipt(s), not counted</p>
                    </div>
                </div>
                <div class="grid gap-8 lg:grid-cols-2">
                    <div>
                        <h4 class="text-sm font-semibold text-gray-700">Approved expenses per event</h4>
                        <div class="flex flex-wrap gap-3 text-xs text-gray-600 mt-1 mb-2">
                            <span class="flex items-center gap-1"><span class="inline-block w-2.5 h-2.5 rounded-sm" style="background: var(--series-1)"></span>Reimbursed</span>
                            <span class="flex items-center gap-1"><span class="inline-block w-2.5 h-2.5 rounded-sm" style="background: var(--series-2)"></span>To reimburse</span>
                        </div>
                        @if(expenses.byEvent().isEmpty())
                            <p class="text-sm text-gray-500">No approved expense yet.</p>
                        @endif
                        <ul class="space-y-2">
                            @for(var line : expenses.byEvent())
                                <li data-tip="${line.label()}&#10;${line.approvedMoney()} approved · ${line.reimbursedMoney()} reimbursed · ${line.receipts()} receipt(s)">
                                    <div class="flex justify-between gap-3 text-xs">
                                        <span class="truncate text-gray-700">${line.label()}</span>
                                        <span class="shrink-0 tabular-nums text-gray-600">${line.approvedMoney()} · ${line.reimbursedPercent()}% reimbursed</span>
                                    </div>
                                    <div class="h-2 bg-gray-100 rounded mt-1">
                                        <div class="h-2 rounded flex overflow-hidden" style="width: ${line.percentOf(expenses.maxByEvent())}%">
                                            <div style="flex: ${line.reimbursedPercent()} 1 0; background: var(--series-1)"></div>
                                            <div style="flex: ${100 - line.reimbursedPercent()} 1 0; background: var(--series-2)"></div>
                                        </div>
                                    </div>
                                </li>
                            @endfor
                        </ul>
                    </div>
                    <div>
                        <h4 class="text-sm font-semibold text-gray-700 mb-2">Reimbursed by organizer</h4>
                        @if(expenses.byOrganizer().isEmpty())
                            <p class="text-sm text-gray-500">Nothing reimbursed yet.</p>
                        @endif
                        <ul class="space-y-2">
                            @for(var line : expenses.byOrganizer())
                                <li data-tip="${line.label()}&#10;${line.reimbursedMoney()} reimbursed · ${line.receipts()} receipt(s)">
                                    <div class="flex justify-between gap-3 text-xs">
                                        <span class="truncate text-gray-700">${line.label()}</span>
                                        <span class="shrink-0 tabular-nums text-gray-600">${line.reimbursedMoney()} · ${line.receipts()} receipt(s)</span>
                                    </div>
                                    <div class="h-2 bg-gray-100 rounded mt-1">
                                        <div class="h-2 rounded" style="width: ${line.percentOf(expenses.maxByOrganizer())}%; background: var(--series-1)"></div>
                                    </div>
                                </li>
                            @endfor
                        </ul>
                    </div>
                </div>
            @endif
        </section>

        @if(!stats.isEmpty())
        <%-- table view of all the numbers --%>
        <details class="mt-8">
            <summary class="cursor-pointer text-sm font-semibold text-gray-700">Table view</summary>
            <div class="overflow-x-auto mt-2">
                <table class="w-full text-xs tabular-nums">
                    <thead class="text-gray-500 text-left">
                    <tr class="border-b border-gray-300">
                        <th class="py-1 pr-3 font-medium">Event</th>
                        <th class="py-1 pr-3 font-medium">Date</th>
                        <th class="py-1 pr-3 font-medium text-right">Seats</th>
                        <th class="py-1 pr-3 font-medium text-right">Fill</th>
                        <th class="py-1 pr-3 font-medium text-right">Checked in</th>
                        <th class="py-1 pr-3 font-medium text-right">No-show</th>
                        <th class="py-1 pr-3 font-medium text-right">Waiting</th>
                        <th class="py-1 pr-3 font-medium text-right">Families</th>
                        <th class="py-1 pr-3 font-medium text-right">Returning</th>
                        <th class="py-1 font-medium text-right">Volunteers</th>
                    </tr>
                    </thead>
                    <tbody>
                    @for(EventStats s : stats)
                        <tr class="border-b border-gray-100">
                            <td class="py-1 pr-3">${s.event().getTitle()}</td>
                            <td class="py-1 pr-3">${s.event().getDate().format(fullDate)}</td>
                            <td class="py-1 pr-3 text-right">${s.seats()}/${s.capacity()}</td>
                            <td class="py-1 pr-3 text-right">${s.fillPercent()}%</td>
                            <td class="py-1 pr-3 text-right">${s.checkedIn()}</td>
                            <td class="py-1 pr-3 text-right">${s.noShows() != null ? s.noShows() + " (" + s.noShowPercent() + "%)" : "—"}</td>
                            <td class="py-1 pr-3 text-right">${s.waiting()}</td>
                            <td class="py-1 pr-3 text-right">${s.families()}</td>
                            <td class="py-1 pr-3 text-right">${s.returning()} (${s.returningPercent()}%)</td>
                            <td class="py-1 text-right">${s.volunteersCheckedIn()}/${s.volunteersAttending()}</td>
                        </tr>
                    @endfor
                    </tbody>
                </table>
            </div>
        </details>
        @endif
    </div>
</div>

<%-- one tooltip for every mark with a data-tip --%>
<div id="viz-tooltip" class="fixed z-50 hidden pointer-events-none bg-gray-900 text-white text-xs rounded px-2 py-1 whitespace-pre-line max-w-xs"></div>
<script>
    (function () {
        const tooltip = document.getElementById("viz-tooltip");
        document.querySelectorAll("[data-tip]").forEach(mark => {
            mark.addEventListener("mousemove", e => {
                tooltip.textContent = mark.dataset.tip;
                tooltip.classList.remove("hidden");
                const x = Math.min(e.clientX + 12, window.innerWidth - tooltip.offsetWidth - 8);
                tooltip.style.left = x + "px";
                tooltip.style.top = (e.clientY + 12) + "px";
            });
            mark.addEventListener("mouseleave", () => tooltip.classList.add("hidden"));
        });
    })();
</script>
`)
