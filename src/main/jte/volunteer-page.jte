@import org.montrealjug.billetterie.ui.I18n
@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.MealOption
@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.entity.VolunteerParticipation

@param Volunteer volunteer
@param Event event = null
@param VolunteerParticipation participation = null
@param List<MealOption> mealOptions
@param List<org.montrealjug.billetterie.service.VolunteerService.WorkshopChoice> workshopChoices = List.of()
@param boolean saved = false
<%-- « I'm coming » sent without a period --%>
@param boolean noPeriod = false

!{var attending = participation == null ? null : participation.getAttending(); }
!{var meal = participation == null ? null : participation.getMealOption(); }
!{var base = "/volunteers/" + volunteer.getEmailSignature(); }

@template.layouts.guest_layout(title = I18n.t("volunteer.title"), content = @`
<div class="overflow-y-auto h-full">
<div class="w-full max-w-2xl mx-auto bg-white md:rounded md:shadow-md p-4 md:p-8 my-0 md:my-4">
    <h1 class="text-2xl font-bold">${I18n.t("volunteer.hello", volunteer.getFirstName())}</h1>
    <p class="text-gray-600">${I18n.t("volunteer.page")}</p>

    @if(saved)
        <p class="mt-3 bg-green-100 text-green-800 px-3 py-2 rounded text-sm">${I18n.t("volunteer.saved")}</p>
    @endif

    @if(event == null)
        <p class="mt-6 text-gray-700">${I18n.t("volunteer.noEvent")}</p>
    @else
        <div class="mt-6 border-t border-gray-200 pt-4">
            <h2 class="text-xl font-semibold">${event.title(I18n.isEnglish())}</h2>
            <p class="text-sm text-gray-500">
                @if(event.getDate() != null)${event.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}@endif
                @if(event.getLocation() != null && !event.getLocation().isBlank()) · ${event.getLocation()}@endif
            </p>
        </div>

        <%-- 1. attending or not --%>
        <section class="mt-6">
            <h3 class="text-lg font-semibold mb-2">${I18n.t("volunteer.participation")}</h3>
            <%-- the morning and/or the afternoon: at least one to come --%>
            !{var morning = participation == null ? null : participation.getMorning(); }
            !{var afternoon = participation == null ? null : participation.getAfternoon(); }
            @if(noPeriod)
                <p class="mb-2 rounded border border-red-300 bg-red-50 p-2 text-sm text-red-800">
                    ${I18n.t("volunteer.noPeriod")}
                </p>
            @endif
            <div class="flex flex-wrap items-end gap-2">
                <form method="POST" action="${base}/participation" class="flex flex-wrap items-center gap-2 rounded-md border-2 border-green-600 p-2" id="periods-form">
                    <input type="hidden" name="attending" value="true">
                    <label class="flex items-center gap-2 px-2 py-1 rounded bg-amber-50 border border-amber-300 cursor-pointer select-none">
                        <input type="checkbox" name="morning" value="true" data-period class="size-5 accent-green-600"
                               checked="${Boolean.TRUE.equals(attending) && !Boolean.FALSE.equals(morning)}">
                        ${I18n.t("period.morning")}
                    </label>
                    <label class="flex items-center gap-2 px-2 py-1 rounded bg-indigo-50 border border-indigo-300 cursor-pointer select-none">
                        <input type="checkbox" name="afternoon" value="true" data-period class="size-5 accent-green-600"
                               checked="${Boolean.TRUE.equals(attending) && !Boolean.FALSE.equals(afternoon)}">
                        ${I18n.t("period.afternoon")}
                    </label>
                    <button type="submit" id="periods-submit"
                            class="px-4 py-2 rounded-md border-2 font-medium bg-green-600 border-green-600 text-white disabled:bg-gray-300 disabled:border-gray-300 disabled:text-gray-600 disabled:cursor-not-allowed">
                        ✓ ${I18n.t("volunteer.coming")}
                    </button>
                </form>
                <form method="POST" action="${base}/participation">
                    <input type="hidden" name="attending" value="false">
                    <button type="submit"
                            class="px-4 py-2 rounded-md border-2 font-medium ${Boolean.FALSE.equals(attending) ? "bg-red-600 border-red-600 text-white" : "border-red-600 text-red-700 hover:bg-red-50"}">
                        ✗ ${I18n.t("volunteer.notComing")}
                    </button>
                </form>
            </div>
            @if(attending == null)
                <p class="text-sm text-gray-500 mt-2">${I18n.t("volunteer.noAnswer")}</p>
            @elseif(Boolean.TRUE.equals(attending))
                <p class="text-sm text-green-800 mt-2">
                    ${I18n.t("volunteer.youCome")}
                    @if(!Boolean.FALSE.equals(morning))<b>${I18n.t("period.morning")}</b>@endif
                    @if(!Boolean.FALSE.equals(morning) && !Boolean.FALSE.equals(afternoon)) + @endif
                    @if(!Boolean.FALSE.equals(afternoon))<b>${I18n.t("period.afternoon")}</b>@endif
                </p>
            @endif
            <script>
                // « I'm coming » once the morning and/or the afternoon is checked
                (() => {
                    const boxes = document.querySelectorAll("[data-period]");
                    const submit = document.getElementById("periods-submit");
                    const update = () => { submit.disabled = !Array.from(boxes).some(box => box.checked); };
                    boxes.forEach(box => box.addEventListener("change", update));
                    update();
                })();
            </script>
        </section>

        <%-- 2. the workshop where they help, for the volunteers who come --%>
        @if(Boolean.TRUE.equals(attending) && !workshopChoices.isEmpty())
            !{var chosenWorkshop = participation.getWorkshopType(); }
            <section class="mt-6" data-workshop-choice>
                <h3 class="text-lg font-semibold mb-2">${I18n.t("volunteer.workshop")}</h3>
                <form method="POST" action="${base}/workshop" class="space-y-2">
                    @for(var choice : workshopChoices)
                        <label class="flex items-center gap-2 p-2 border border-gray-300 rounded-md cursor-pointer hover:bg-gray-50">
                            <input type="radio" name="workshopType" value="${choice.type().name()}"
                                   checked="${chosenWorkshop == choice.type()}">
                            <span>${choice.title(I18n.isEnglish())}
                                @if(choice.minAge() != null && choice.maxAge() != null)
                                    <span class="text-sm text-gray-500">(${I18n.t("workshop.ages", choice.minAge().toString(), choice.maxAge().toString())})</span>
                                @endif
                            </span>
                        </label>
                    @endfor
                    <label class="flex items-center gap-2 p-2 border border-gray-300 rounded-md cursor-pointer hover:bg-gray-50">
                        <input type="radio" name="workshopType" value="" checked="${chosenWorkshop == null}">
                        <span>${I18n.t("volunteer.workshopAny")}</span>
                    </label>
                    <button type="submit" class="bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                        ${I18n.t("volunteer.confirmChoice")}
                    </button>
                </form>
            </section>
        @endif

        <%-- 3. meal choice, for the volunteers who come --%>
        @if(Boolean.TRUE.equals(attending))
            <section class="mt-6">
                <h3 class="text-lg font-semibold mb-2">${I18n.t("volunteer.meal")}</h3>
                @if(mealOptions.isEmpty())
                    <p class="text-sm text-gray-500">${I18n.t("volunteer.noMeal")}</p>
                @else
                    @if(meal != null)
                        <p class="mb-2">${I18n.t("volunteer.choice")} <strong>${meal.getLabel()}</strong></p>
                    @endif
                    <%-- open while no meal is chosen, behind "change" once chosen --%>
                    <details open="${meal == null}">
                        <summary class="cursor-pointer text-sm text-blue-600 ${meal == null ? "hidden" : ""}">${I18n.t("volunteer.changeChoice")}</summary>
                        <form method="POST" action="${base}/meal" class="mt-2 space-y-2">
                            @for(MealOption option : mealOptions)
                                <label class="flex items-center gap-2 p-2 border border-gray-300 rounded-md cursor-pointer hover:bg-gray-50">
                                    <input type="radio" name="mealOptionId" value="${option.getId()}" required
                                           checked="${meal != null && meal.getId().equals(option.getId())}">
                                    <span>${option.getLabel()}</span>
                                </label>
                            @endfor
                            <button type="submit" class="bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                                ${I18n.t("volunteer.confirmChoice")}
                            </button>
                        </form>
                    </details>
                @endif
            </section>
        @endif
    @endif

    <%-- 4. dietary needs, kept for every event --%>
    <section class="mt-8 border-t border-gray-200 pt-4">
        <h3 class="text-lg font-semibold mb-2">${I18n.t("volunteer.diet")}</h3>
        <form method="POST" action="${base}/diet" class="space-y-4">
            @template.layouts.diet_fields(volunteer = volunteer)
            <button type="submit" class="bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                ${I18n.t("form.save")}
            </button>
        </form>
    </section>

    <p class="mt-8 text-xs text-gray-400">${I18n.t("volunteer.keepLink")}</p>
</div>
</div>
`)
