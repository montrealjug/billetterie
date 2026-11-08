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
@param boolean saved = false

!{var attending = participation == null ? null : participation.getAttending(); }
!{var meal = participation == null ? null : participation.getMealOption(); }
!{var base = "/volunteers/" + volunteer.getEmailSignature(); }

@template.layouts.guest_layout(title = "Bénévole / Volunteer", content = @`
<div class="overflow-y-auto h-full">
<div class="w-full max-w-2xl mx-auto bg-white md:rounded md:shadow-md p-4 md:p-8 my-0 md:my-4">
    <h1 class="text-2xl font-bold">Bonjour ${volunteer.getFirstName()} !</h1>
    <p class="text-gray-600">Votre page bénévole / Your volunteer page</p>

    @if(saved)
        <p class="mt-3 bg-green-100 text-green-800 px-3 py-2 rounded text-sm">Enregistré, merci ! / Saved, thank you!</p>
    @endif

    @if(event == null)
        <p class="mt-6 text-gray-700">Aucun événement à venir pour le moment. / No upcoming event for now.</p>
    @else
        <div class="mt-6 border-t border-gray-200 pt-4">
            <h2 class="text-xl font-semibold">${event.getTitle()}</h2>
            <p class="text-sm text-gray-500">
                @if(event.getDate() != null)${event.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}@endif
                @if(event.getLocation() != null && !event.getLocation().isBlank()) · ${event.getLocation()}@endif
            </p>
        </div>

        <%-- 1. attending or not --%>
        <section class="mt-6">
            <h3 class="text-lg font-semibold mb-2">Votre participation / Your participation</h3>
            <div class="flex flex-wrap gap-2">
                <form method="POST" action="${base}/participation">
                    <input type="hidden" name="attending" value="true">
                    <button type="submit"
                            class="px-4 py-2 rounded-md border-2 font-medium ${Boolean.TRUE.equals(attending) ? "bg-green-600 border-green-600 text-white" : "border-green-600 text-green-700 hover:bg-green-50"}">
                        ✓ Je participe / I'm coming
                    </button>
                </form>
                <form method="POST" action="${base}/participation">
                    <input type="hidden" name="attending" value="false">
                    <button type="submit"
                            class="px-4 py-2 rounded-md border-2 font-medium ${Boolean.FALSE.equals(attending) ? "bg-red-600 border-red-600 text-white" : "border-red-600 text-red-700 hover:bg-red-50"}">
                        ✗ Je ne participe pas / I'm not coming
                    </button>
                </form>
            </div>
            @if(attending == null)
                <p class="text-sm text-gray-500 mt-2">Vous n'avez pas encore répondu. / You haven't answered yet.</p>
            @endif
        </section>

        <%-- 2. meal choice, for the volunteers who come --%>
        @if(Boolean.TRUE.equals(attending))
            <section class="mt-6">
                <h3 class="text-lg font-semibold mb-2">Votre repas / Your meal</h3>
                @if(mealOptions.isEmpty())
                    <p class="text-sm text-gray-500">Le choix des repas n'est pas encore disponible. / The meal choice isn't available yet.</p>
                @else
                    @if(meal != null)
                        <p class="mb-2">Votre choix / Your choice: <strong>${meal.getLabel()}</strong></p>
                    @endif
                    <%-- open while no meal is chosen, behind "change" once chosen --%>
                    <details open="${meal == null}">
                        <summary class="cursor-pointer text-sm text-blue-600 ${meal == null ? "hidden" : ""}">Modifier mon choix / Change my choice</summary>
                        <form method="POST" action="${base}/meal" class="mt-2 space-y-2">
                            @for(MealOption option : mealOptions)
                                <label class="flex items-center gap-2 p-2 border border-gray-300 rounded-md cursor-pointer hover:bg-gray-50">
                                    <input type="radio" name="mealOptionId" value="${option.getId()}" required
                                           checked="${meal != null && meal.getId().equals(option.getId())}">
                                    <span>${option.getLabel()}</span>
                                </label>
                            @endfor
                            <button type="submit" class="bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                                Valider mon choix / Confirm my choice
                            </button>
                        </form>
                    </details>
                @endif
            </section>
        @endif
    @endif

    <%-- 3. dietary needs, kept for every event --%>
    <section class="mt-8 border-t border-gray-200 pt-4">
        <h3 class="text-lg font-semibold mb-2">Besoins alimentaires / Dietary needs</h3>
        <form method="POST" action="${base}/diet" class="space-y-4">
            @template.layouts.diet_fields(volunteer = volunteer)
            <button type="submit" class="bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                Enregistrer / Save
            </button>
        </form>
    </section>

    <p class="mt-8 text-xs text-gray-400">Gardez ce lien : il vous permet de modifier vos réponses. / Keep this link: it lets you change your answers.</p>
</div>
</div>
`)
