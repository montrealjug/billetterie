@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.service.BookerFeedbackService.FeedbackRow

@param Event event
@param List<FeedbackRow> rows
@param int askedCount
@param String averageRating = null

!{var day = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(Event.ZONE); }

@template.layouts.admin_layout(title = "Parents' feedback", content = @`
<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-4xl">
        <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
            <div>
                <h2 class="text-lg font-semibold text-gray-700">Parents' feedback — ${event.getTitle()}</h2>
                <p class="text-sm text-gray-600">
                    ${rows.size()} answer(s) from ${askedCount} parent(s) of children who came
                    @if(averageRating != null)
                        · average <span class="font-semibold text-yellow-600">${averageRating}/5</span>
                    @endif
                </p>
            </div>
            <a href="/admin/events" class="text-sm text-blue-600 hover:underline">&larr; Back to events</a>
        </div>
        @if(rows.isEmpty())
            <p class="text-sm text-gray-500">No feedback yet. Use « ✉ Parents' feedback » on the Events page to ask the parents of the children who came.</p>
        @else
            <ul class="divide-y divide-gray-200">
                @for(FeedbackRow row : rows)
                    <li class="py-3 text-sm">
                        <p class="flex flex-wrap items-center gap-x-2 gap-y-1">
                            <span class="font-medium">${row.booker().getFirstName()} ${row.booker().getLastName()}</span>
                            <span class="text-yellow-600" aria-label="${row.feedback().getRating()} out of 5">${"★".repeat(row.feedback().getRating())}${"☆".repeat(5 - row.feedback().getRating())}</span>
                            <span class="text-xs text-gray-400">${day.format(row.feedback().getUpdateTime())}</span>
                        </p>
                        <p class="mt-1 flex flex-wrap gap-1">
                            @for(var child : row.children())
                                <span class="px-1.5 rounded bg-teal-50 text-teal-800 border border-teal-200 text-xs" title="Child and workshop">👧 ${child.firstName()} · ${child.workshop()}</span>
                            @endfor
                        </p>
                        @if(row.feedback().getComment() != null)
                            <p class="mt-1 text-gray-700 whitespace-pre-line">${row.feedback().getComment()}</p>
                        @endif
                    </li>
                @endfor
            </ul>
        @endif
    </div>
</div>
`)
