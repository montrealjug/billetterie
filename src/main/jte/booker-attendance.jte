@import org.montrealjug.billetterie.ui.I18n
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
<%-- the confirmation was sent without every child with a seat checked --%>
@param boolean missing = false

<%-- a parent confirms that their children come (email « Confirm presence »), with their personal link --%>
!{var when = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(Event.ZONE); }
@template.layouts.guest_layout(title = "Confirm presence", content = @`
<div class="flex flex-col items-center w-full bg-gray-100 py-2 md:p-4">
    <div class="w-full max-w-xl bg-white rounded-lg shadow-sm md:shadow-md p-4 md:p-6 flex flex-col gap-4">
        <div>
            <h2 class="text-2xl font-bold text-gray-900">${event.title(I18n.isEnglish())}</h2>
            <p class="mt-1 flex flex-wrap gap-x-4 text-gray-700">
                <span>📅 <strong>${Utils.DATE_FORMAT.format(event.getDate())}</strong></span>
                @if(event.getLocation() != null && !event.getLocation().isBlank())
                    <span>📍 ${event.getLocation()}</span>
                @endif
            </p>
        </div>

        @if(children.isEmpty())
            <p class="rounded border border-gray-200 bg-gray-50 p-3 text-gray-700">
                ${I18n.t("attendance.noChild")}
            </p>
        @else
            !{var seatedCount = children.stream().filter(registration -> !registration.isWaiting()).count(); }
            <form method="post" action="/bookings/${signature}/attendance/${event.getId()}" id="attendance-form" class="flex flex-col gap-4">
            <div>
                <p class="font-semibold text-gray-800">${I18n.t("attendance.children")}</p>
                @if(confirmedTime == null && seatedCount > 0)
                    <p class="text-sm text-gray-600">${I18n.t("attendance.checkEach")}</p>
                @endif
                <ul class="mt-2 flex flex-col gap-1">
                    @for(var registration : children)
                        @if(registration.isWaiting())
                            <%-- a waiting list is not confirmed: no box --%>
                            <li class="rounded bg-gray-50 px-3 py-2 text-sm text-orange-700">
                                ⏳ <b>${registration.participant().getFirstName()}</b>
                                · ${Utils.TIME_FORMAT.format(registration.presentationActivity().time())}
                                · @template.layouts.bilingual_text(text = registration.presentationActivity().title(), english = registration.presentationActivity().titleEn())
                                <span class="block text-xs font-semibold">${I18n.t("attendance.waiting")}</span>
                            </li>
                        @else
                            <li>
                                <label class="flex items-start gap-3 rounded border border-gray-200 bg-gray-50 px-3 py-2 text-sm text-gray-800 ${confirmedTime == null ? "cursor-pointer hover:bg-green-50" : ""}">
                                    @if(confirmedTime == null)
                                        <input type="checkbox" name="children" value="${registration.participant().getId()}" data-seated-child
                                               class="mt-0.5 size-5 shrink-0 accent-green-600 cursor-pointer">
                                    @else
                                        <span class="text-green-600 font-bold" aria-label="Confirmed">✓</span>
                                    @endif
                                    <span>👧 <b>${registration.participant().getFirstName()}</b>
                                        · ${Utils.TIME_FORMAT.format(registration.presentationActivity().time())}
                                        · @template.layouts.bilingual_text(text = registration.presentationActivity().title(), english = registration.presentationActivity().titleEn())</span>
                                </label>
                            </li>
                        @endif
                    @endfor
                </ul>
            </div>

            @if(missing && confirmedTime == null)
                <p class="rounded border border-red-300 bg-red-50 p-2 text-sm text-red-800">
                    ${I18n.t("attendance.missing")}
                </p>
            @endif

            @if(seatedCount == 0)
                <p class="rounded border border-orange-200 bg-orange-50 p-3 text-sm text-orange-900">
                    ${I18n.t("attendance.allWaiting")}
                </p>
            @elseif(confirmedTime != null)
                <div class="rounded-lg border-2 border-green-300 bg-green-50 p-3 text-green-900">
                    <p class="font-semibold">✓ ${justConfirmed ? I18n.t("attendance.thanks") : I18n.t("attendance.already")}</p>
                    <p class="text-sm">${I18n.t("attendance.on", when.format(confirmedTime))}</p>
                </div>
            @else
                <%-- grey until every child with a seat is checked --%>
                <button type="submit" id="attendance-submit" disabled
                        class="w-full bg-green-600 text-white font-semibold text-lg px-4 py-3 rounded-lg hover:bg-green-700 focus:outline-none focus:ring focus:ring-green-300 disabled:bg-gray-300 disabled:text-gray-600 disabled:cursor-not-allowed">
                    ✓ ${I18n.t("attendance.confirm")}
                </button>
            @endif
            </form>

            <p class="text-sm text-gray-600">
                ${I18n.t("attendance.cantCome")}
                <a href="/bookings/${signature}" class="mt-1 inline-block text-d4k-orange underline">${I18n.t("booking.mine")} →</a>
            </p>
        @endif
    </div>
</div>
<script>
    (() => {
        const boxes = document.querySelectorAll("[data-seated-child]");
        const submit = document.getElementById("attendance-submit");
        if (!submit) return;
        const update = () => { submit.disabled = !Array.from(boxes).every(box => box.checked); };
        boxes.forEach(box => box.addEventListener("change", update));
        update();
    })();
</script>
`)
