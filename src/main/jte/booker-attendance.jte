@import java.time.Instant
@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.ui.PresentationActivityParticipant
@import org.montrealjug.billetterie.ui.Utils

@param Event event
@param String signature
@param List<PresentationActivityParticipant> children
@param Instant confirmedTime = null
@param boolean justConfirmed = false

<%-- a parent confirms that their children come (email « Confirm presence »), with their personal link --%>
!{var when = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(Event.ZONE); }
@template.layouts.guest_layout(title = "Confirm presence", content = @`
<div class="flex flex-col items-center w-full bg-gray-100 py-2 md:p-4">
    <div class="w-full max-w-xl bg-white rounded-lg shadow-sm md:shadow-md p-4 md:p-6 flex flex-col gap-4">
        <div>
            <h2 class="text-2xl font-bold text-gray-900">${event.getTitle()}</h2>
            <p class="mt-1 flex flex-wrap gap-x-4 text-gray-700">
                <span>📅 <strong>${Utils.DATE_FORMAT.format(event.getDate())}</strong></span>
                @if(event.getLocation() != null && !event.getLocation().isBlank())
                    <span>📍 ${event.getLocation()}</span>
                @endif
            </p>
        </div>

        @if(children.isEmpty())
            <p class="rounded border border-gray-200 bg-gray-50 p-3 text-gray-700">
                Aucun enfant inscrit à cet événement. / No child registered to this event.
            </p>
        @else
            <div>
                <p class="font-semibold text-gray-800">Vos enfants inscrits / Your registered children</p>
                <ul class="mt-2 flex flex-col gap-1">
                    @for(var registration : children)
                        <li class="rounded bg-gray-50 px-3 py-2 text-sm ${registration.isWaiting() ? "text-orange-700" : "text-gray-800"}">
                            ${registration.isWaiting() ? "⏳" : "👧"} <b>${registration.participant().getFirstName()}</b>
                            · ${Utils.TIME_FORMAT.format(registration.presentationActivity().time())}
                            · @template.layouts.bilingual_text(text = registration.presentationActivity().title())
                            @if(registration.isWaiting())<span class="text-xs font-semibold">(liste d'attente / waiting list)</span>@endif
                        </li>
                    @endfor
                </ul>
            </div>

            @if(confirmedTime != null)
                <div class="rounded-lg border-2 border-green-300 bg-green-50 p-3 text-green-900">
                    <p class="font-semibold">✓ ${justConfirmed ? "Merci ! Présence confirmée." : "Présence déjà confirmée."} / ${justConfirmed ? "Thank you! Presence confirmed." : "Presence already confirmed."}</p>
                    <p class="text-sm">Le / On ${when.format(confirmedTime)}. À bientôt ! / See you soon!</p>
                </div>
            @else
                <form method="post" action="/bookings/${signature}/attendance/${event.getId()}">
                    <button type="submit"
                            class="w-full bg-green-600 text-white font-semibold text-lg px-4 py-3 rounded-lg hover:bg-green-700 focus:outline-none focus:ring focus:ring-green-300">
                        ✓ Je confirme leur présence / I confirm their presence
                    </button>
                </form>
            @endif

            <p class="text-sm text-gray-600">
                Un enfant ne peut plus venir ? Retirez-le de son atelier : sa place ira à un enfant de la liste d'attente.
                <span class="block">A child can't come anymore? Remove them from their workshop: their seat goes to a child of the waiting list.</span>
                <a href="/bookings/${signature}" class="mt-1 inline-block text-d4k-orange underline">Mes inscriptions / My registrations →</a>
            </p>
        @endif
    </div>
</div>
`)
