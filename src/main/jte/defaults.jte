@import java.util.List
@import org.montrealjug.billetterie.entity.DefaultWorkshop
@import org.montrealjug.billetterie.ui.PresentationEvent
@import org.montrealjug.billetterie.ui.Utils

@param List<DefaultWorkshop> workshops
@param PresentationEvent latestEvent = null

<%-- the workshops every new event gets (with « Add the default workshops » of Create Event) --%>
@template.layouts.admin_layout(title = "Defaults", content = @`
<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-5xl">
        <div class="flex flex-wrap items-start justify-between gap-2 mb-4">
            <div>
                <h2 class="text-lg font-semibold text-gray-700">Default workshops</h2>
                <p class="text-sm text-gray-600">
                    A new event gets these workshops, on its date (box « Add the default workshops » of Create Event).
                    Each one has its French and English texts, shown by the language tab of the public pages.
                </p>
            </div>
            <div class="flex flex-wrap gap-2">
                <a href="/admin/defaults/new"
                   class="bg-green-600 text-white text-sm font-medium px-3 py-1.5 rounded hover:bg-green-700 focus:outline-none focus:ring focus:ring-green-300">
                    ＋ Add a default workshop
                </a>
                <a href="/admin/events" class="text-sm text-blue-600 hover:underline self-center">&larr; Back to events</a>
            </div>
        </div>

        @if(workshops.isEmpty())
            <div class="rounded border border-dashed border-gray-300 p-4 text-sm text-gray-600">
                <p>No default workshop yet.</p>
                @if(latestEvent != null)
                    <form method="post" action="/admin/defaults/copy-from/${latestEvent.id()}" class="mt-2">
                        <button type="submit"
                                class="bg-white border border-gray-300 text-gray-700 px-3 py-1.5 rounded hover:bg-gray-50 focus:outline-none focus:ring focus:ring-blue-300">
                            ⧉ Start from the ${latestEvent.activities().size()} workshops of « ${latestEvent.title()} »
                        </button>
                    </form>
                    <p class="mt-1 text-xs text-gray-500">Their « titre / title » is split in French and English; check each one after.</p>
                @endif
            </div>
        @else
            <ul class="grid gap-3 md:grid-cols-2">
                @for(DefaultWorkshop workshop : workshops)
                    <li class="flex gap-3 rounded-lg border border-gray-200 p-3">
                        <div class="size-14 shrink-0">
                            @if(workshop.getImageUrl() != null)
                                <img src="${workshop.getImageUrl()}" alt="" loading="lazy" class="size-full object-cover rounded">
                            @else
                                <div class="size-full rounded bg-gray-100 text-gray-400 text-xs flex items-center justify-center text-center">site image</div>
                            @endif
                        </div>
                        <div class="min-w-0 grow">
                            <p class="text-sm font-bold text-gray-900">${Utils.TIME_FORMAT.format(workshop.getStartTime())}
                                <span class="font-normal text-gray-500">· ${workshop.getMaxParticipants()} seats · ${workshop.getMaxWaitingQueue()} waiting</span></p>
                            <p class="text-sm font-medium text-gray-800">🇫🇷 ${workshop.getTitleFr()}</p>
                            @if(workshop.getTitleEn() != null)
                                <p class="text-sm text-gray-600">🇬🇧 ${workshop.getTitleEn()}</p>
                            @else
                                <p class="text-xs text-orange-700">No English title yet</p>
                            @endif
                            <div class="mt-2 flex gap-2">
                                <a href="/admin/defaults/${workshop.getId()}"
                                   class="bg-blue-500 text-white text-xs px-2.5 py-1 rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">✎ Edit</a>
                                @if(org.montrealjug.billetterie.security.CurrentUser.isAdmin())
                                <form method="post" action="/admin/defaults/${workshop.getId()}/delete"
                                      onsubmit="return confirm('Delete this default workshop? The events already created keep theirs.');">
                                    <button type="submit"
                                            class="bg-white border border-red-300 text-red-600 text-xs px-2.5 py-1 rounded hover:bg-red-50 focus:outline-none focus:ring focus:ring-red-300">🗑 Delete</button>
                                </form>
                                @endif
                            </div>
                        </div>
                    </li>
                @endfor
            </ul>
        @endif
    </div>
</div>
`)
