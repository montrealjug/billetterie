@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.ui.PresentationEvent

@param PresentationEvent event

<%-- the event on the public pages: its title, then its date and its place, big, to be seen first --%>
<div class="bg-white rounded-lg p-4 shadow-sm md:shadow-none md:p-0 flex flex-col gap-3" data-event-header>
    <h2 class="text-2xl md:text-3xl font-bold text-gray-900">${event.title()}</h2>
    <div class="grid gap-2 sm:grid-cols-2">
        <div class="flex items-center gap-3 rounded-lg border-2 border-d4k-orange bg-orange-50 px-3 py-2">
            <span class="text-3xl leading-none" aria-hidden="true">📅</span>
            <div>
                <p class="text-xs font-semibold uppercase tracking-wide text-orange-800">${I18n.t("event.date")}</p>
                <p class="text-lg md:text-xl font-bold text-gray-900 first-letter:uppercase" data-event-date>${I18n.longDate(event.date())}</p>
            </div>
        </div>
        @if(event.location() != null && !event.location().isBlank())
            <a href="https://www.google.com/maps/search/?api=1&query=${java.net.URLEncoder.encode(event.location(), java.nio.charset.StandardCharsets.UTF_8)}"
               target="_blank" rel="noopener"
               class="flex items-center gap-3 rounded-lg border-2 border-d4k-orange bg-orange-50 px-3 py-2 hover:bg-orange-100">
                <span class="text-3xl leading-none" aria-hidden="true">📍</span>
                <div>
                    <p class="text-xs font-semibold uppercase tracking-wide text-orange-800">${I18n.t("event.location")}</p>
                    <p class="text-lg md:text-xl font-bold text-gray-900" data-event-location>${event.location()}</p>
                    <p class="text-xs text-gray-600 underline">${I18n.t("event.map")}</p>
                </div>
            </a>
        @endif
    </div>
</div>
