@import java.util.List
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.MealOption
@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.entity.VolunteerParticipation
@import org.montrealjug.billetterie.ui.EventMealsController.MealGroup

@param Event event
@param List<MealOption> options
@param List<MealGroup> groups
@param List<Volunteer> withoutMeal
@param List<VolunteerParticipation> participations
@param int attendingCount
@param String errorMessage = null

@template.layouts.admin_layout(title = "Meals", content = @`

<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">
        <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
            <div>
                <h2 class="text-lg font-semibold text-gray-700">${event.getTitle()}</h2>
                <p class="text-sm text-gray-500">${attendingCount} attending volunteer(s) · ${withoutMeal.size()} without a meal choice</p>
            </div>
            <a href="/admin/events" class="text-sm text-blue-600 hover:underline">&larr; Back to events</a>
        </div>
        @if(errorMessage != null)
            <p class="mb-3 bg-red-100 border border-red-400 text-red-700 px-3 py-2 rounded text-sm">${errorMessage}</p>
        @endif

        <div class="grid gap-6 md:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
            <%-- the choices offered to the volunteers --%>
            <section>
                <h3 class="text-sm font-semibold text-gray-700 uppercase mb-2">Meal options</h3>
                @if(options.isEmpty())
                    <p class="text-sm text-gray-500 mb-2">No option yet: the volunteers can't choose a meal.</p>
                @endif
                <ul class="space-y-1.5 mb-4">
                    @for(MealOption option : options)
                        <li class="flex items-center gap-2">
                            <form method="POST" action="/admin/events/${event.getId()}/meals/${option.getId()}" class="flex flex-1 gap-2">
                                <input type="text" name="label" value="${option.getLabel()}" required aria-label="Meal option"
                                       class="flex-1 min-w-0 px-2 py-1 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
                                <button type="submit" class="bg-blue-500 text-white text-xs px-2.5 py-1 rounded hover:bg-blue-600">Save</button>
                            </form>
                            @if(org.montrealjug.billetterie.security.CurrentUser.isAdmin())
                            <form method="POST" action="/admin/events/${event.getId()}/meals/${option.getId()}/delete"
                                  onsubmit="return confirm('Delete this option? The volunteers who chose it will have to choose again.');">
                                <button type="submit" class="bg-red-500 text-white text-xs px-2.5 py-1 rounded hover:bg-red-600">Delete</button>
                            </form>
                            @endif
                        </li>
                    @endfor
                </ul>
                <form method="POST" action="/admin/events/${event.getId()}/meals">
                    <label for="labels" class="block text-sm font-medium text-gray-700 mb-1">Add options (one per line)</label>
                    <textarea id="labels" name="labels" rows="4" required
                              placeholder="Pizza margherita&#10;Pizza végétarienne&#10;Sandwich sans gluten"
                              class="w-full px-2 py-1 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300"></textarea>
                    <button type="submit" class="mt-1 bg-green-500 text-white text-sm px-3 py-1.5 rounded hover:bg-green-600">Add</button>
                </form>
            </section>

            <%-- results: grouped by meal, or by person --%>
            <section>
                <div class="flex items-center gap-1 border-b border-gray-300 mb-3" role="tablist">
                    <button type="button" data-meal-view="grouped" class="px-3 py-1.5 text-sm border-b-2 -mb-px">By meal</button>
                    <button type="button" data-meal-view="people" class="px-3 py-1.5 text-sm border-b-2 -mb-px">By person</button>
                </div>

                <%-- what the kitchen must know: dietary needs of the attending volunteers --%>
                !{var attendingVolunteers = participations.stream().filter(p -> Boolean.TRUE.equals(p.getAttending())).map(VolunteerParticipation::getVolunteer).toList(); }
                !{var withNeeds = attendingVolunteers.stream().filter(Volunteer::hasDietaryNeeds).toList(); }
                @if(!withNeeds.isEmpty())
                    <div class="mb-4 p-3 rounded bg-orange-50 border border-orange-200 text-sm">
                        <p class="font-medium text-orange-900 mb-1">Dietary needs (${withNeeds.size()} attending volunteer(s))</p>
                        <ul class="space-y-0.5">
                            @for(Volunteer v : withNeeds)
                                <li class="flex flex-wrap items-center gap-1 text-xs">
                                    <span class="font-medium text-gray-800">${v.getFirstName()} ${v.getLastName()}:</span>
                                    @template.layouts.diet_badges(volunteer = v)
                                </li>
                            @endfor
                        </ul>
                    </div>
                @endif

                <div data-meal-panel="grouped">
                    @for(MealGroup group : groups)
                        !{var percent = attendingCount == 0 ? 0 : group.volunteers().size() * 100 / attendingCount; }
                        <div class="mb-3">
                            <div class="flex justify-between text-sm">
                                <span class="font-medium">${group.option().getLabel()}</span>
                                <span class="tabular-nums text-gray-600">${group.volunteers().size()}</span>
                            </div>
                            <div class="h-1.5 bg-gray-200 rounded mt-1">
                                <div class="h-1.5 rounded bg-blue-500" style="width: ${percent}%"></div>
                            </div>
                            @if(!group.volunteers().isEmpty())
                                <p class="text-xs text-gray-500 mt-1">
                                    @for(var entry : gg.jte.support.ForSupport.of(group.volunteers()))
                                        ${entry.get().getFirstName()} ${entry.get().getLastName()}@if(!entry.isLast()), @endif
                                    @endfor
                                </p>
                            @endif
                        </div>
                    @endfor
                    @if(!withoutMeal.isEmpty())
                        <div class="mb-3">
                            <div class="flex justify-between text-sm text-yellow-800">
                                <span class="font-medium">No choice yet</span>
                                <span class="tabular-nums">${withoutMeal.size()}</span>
                            </div>
                            <p class="text-xs text-gray-500 mt-1">
                                @for(var entry : gg.jte.support.ForSupport.of(withoutMeal))
                                    ${entry.get().getFirstName()} ${entry.get().getLastName()}@if(!entry.isLast()), @endif
                                @endfor
                            </p>
                        </div>
                    @endif
                    @if(attendingCount == 0)
                        <p class="text-sm text-gray-500">No volunteer has confirmed their participation yet.</p>
                    @endif
                </div>

                <div data-meal-panel="people" hidden>
                    @if(participations.isEmpty())
                        <p class="text-sm text-gray-500">No volunteer has answered yet.</p>
                    @endif
                    <ul class="divide-y divide-gray-200 text-sm">
                        @for(VolunteerParticipation participation : participations)
                            <li class="flex flex-wrap justify-between gap-2 py-1.5">
                                <span class="flex flex-wrap items-center gap-1">
                                    ${participation.getVolunteer().getFirstName()} ${participation.getVolunteer().getLastName()}
                                    <span class="flex flex-wrap gap-1 text-xs">@template.layouts.diet_badges(volunteer = participation.getVolunteer())</span>
                                </span>
                                @if(Boolean.FALSE.equals(participation.getAttending()))
                                    <span class="text-xs px-2 rounded bg-red-100 text-red-800">not attending</span>
                                @elseif(participation.getMealOption() != null)
                                    <span class="text-xs px-2 rounded bg-blue-50 text-blue-800">${participation.getMealOption().getLabel()}</span>
                                @elseif(Boolean.TRUE.equals(participation.getAttending()))
                                    <span class="text-xs px-2 rounded bg-yellow-100 text-yellow-800">no meal chosen</span>
                                @else
                                    <span class="text-xs px-2 rounded bg-gray-100 text-gray-500">no answer</span>
                                @endif
                            </li>
                        @endfor
                    </ul>
                </div>
            </section>
        </div>
    </div>
</div>

<script>
    (function () {
        const tabs = document.querySelectorAll("[data-meal-view]");
        function show(view) {
            document.querySelectorAll("[data-meal-panel]").forEach(panel => { panel.hidden = panel.dataset.mealPanel !== view; });
            tabs.forEach(tab => {
                const active = tab.dataset.mealView === view;
                tab.classList.toggle("border-blue-500", active);
                tab.classList.toggle("font-semibold", active);
                tab.classList.toggle("border-transparent", !active);
                tab.classList.toggle("text-gray-500", !active);
            });
        }
        tabs.forEach(tab => tab.addEventListener("click", () => show(tab.dataset.mealView)));
        show("grouped");
    })();
</script>
`)
