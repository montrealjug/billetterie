@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.ui.DataController.EventStats

@param List<EventStats> stats
@param String kind
@param String color

<%-- one bar per event with a percentage (0-100%), single series; used by the data page --%>
!{var shortDate = DateTimeFormatter.ofPattern("MM/yy"); }
!{var fullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy"); }
<div class="relative h-40 border-b border-gray-300" style="background: repeating-linear-gradient(to top, transparent 0, transparent calc(25% - 1px), var(--grid) calc(25% - 1px), var(--grid) 25%);">
    <div class="absolute inset-0 flex items-end gap-2 px-1">
        @for(EventStats s : stats)
            !{Integer value = "noShow".equals(kind) ? s.noShowPercent() : Integer.valueOf(s.returningPercent()); }
            !{var detail = "noShow".equals(kind)
                ? (s.noShows() == null ? "not yet (upcoming event)" : s.noShows() + " of " + s.seats() + " seated children")
                : s.returning() + " of " + s.families() + " families already came before"; }
            <div class="flex-1 h-full flex flex-col justify-end items-center min-w-0"
                 data-tip="${s.event().getTitle()} (${s.event().getDate().format(fullDate)})&#10;${value != null ? value + "%" : "—"}: ${detail}">
                @if(value != null)
                    <span class="text-[11px] text-gray-600 tabular-nums">${value}%</span>
                    <div class="bar-end w-full max-w-10" style="height: ${value}%; background: ${color}"></div>
                @else
                    <span class="text-[11px] text-gray-400">—</span>
                @endif
            </div>
        @endfor
    </div>
</div>
<div class="flex gap-2 px-1 mt-1">
    @for(EventStats s : stats)
        <span class="flex-1 text-center text-[11px] text-gray-500 tabular-nums">${s.event().getDate().format(shortDate)}</span>
    @endfor
</div>
<div class="flex justify-between text-[10px] text-gray-400 mt-0.5 px-1"><span>0%</span><span>scale: 0–100%</span></div>
