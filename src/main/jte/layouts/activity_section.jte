@import org.montrealjug.billetterie.ui.I18n
@import java.util.List
@import org.montrealjug.billetterie.entity.Activity.RegistrationStatus
@import org.montrealjug.billetterie.ui.PresentationActivity
@import org.montrealjug.billetterie.ui.Utils

@param String icon
@param String label
@param List<PresentationActivity> activities
@param String sectionClass
@param String badgeClass

<%-- a period of the day (morning / afternoon) with its workshops, on the public page --%>
@if(!activities.isEmpty())
    <section class="rounded-lg border-2 ${sectionClass} p-3 md:p-4">
        <h3 class="flex flex-wrap items-baseline gap-x-3 text-xl font-bold text-gray-900 mb-3">
            <span>${label}</span>
            <span class="text-sm font-semibold px-2 py-0.5 rounded ${badgeClass}">
                ${Utils.TIME_FORMAT.format(activities.getFirst().time())}@if(!activities.getFirst().time().equals(activities.getLast().time())) – ${Utils.TIME_FORMAT.format(activities.getLast().time())}@endif
            </span>
        </h3>
        <div class="grid gap-3 md:grid-cols-2">
            @for(PresentationActivity activity : activities)
                <article class="bg-white rounded-lg shadow-sm p-3 flex gap-3">
                    <div class="size-14 shrink-0 md:size-16">
                        @template.layouts.image_with_fallback(
                            entityType = "activity",
                            imageUrl = activity.imageUrl(),
                            cssClass = "object-cover object-center size-full rounded-lg",
                            id = activity.id()
                        )
                    </div>
                    <div class="grow-1 min-w-0 flex flex-col">
                        <div class="flex items-start justify-between gap-2">
                            <time class="shrink-0 text-lg font-bold text-gray-900">${Utils.TIME_FORMAT.format(activity.time())}</time>
                            @if(activity.registrationStatus() == RegistrationStatus.OPEN)
                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-green-100 text-green-800 text-right">
                                    ${I18n.t("workshop.seatsLeft", activity.maxParticipants() - activity.participants().size())}
                                </span>
                            @elseif(activity.registrationStatus() == RegistrationStatus.WAITING_LIST)
                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-orange-100 text-orange-800 text-right">
                                    ${I18n.t("workshop.waitingList")} ${activity.waitingParticipants().size()}/${activity.maxWaitingQueue()}
                                </span>
                            @else
                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-red-100 text-red-800 text-right">${I18n.t("workshop.full")}</span>
                            @endif
                        </div>
                        <h4 class="mt-1 font-semibold text-gray-800"><span data-workshop-title>@template.layouts.bilingual_text(text = activity.title(), english = activity.titleEn())</span> @template.layouts.workshop_ages(activity = activity)</h4>
                        <details name="activity" class="mt-1">
                            <summary class="text-sm text-gray-600 underline cursor-pointer">${I18n.t("workshop.details")}</summary>
                            <div class="event-description mt-2 text-sm text-gray-700">$unsafe{activity.description()}</div>
                        </details>
                    </div>
                </article>
            @endfor
        </div>
    </section>
@endif
