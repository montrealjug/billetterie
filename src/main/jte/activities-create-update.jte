@import org.montrealjug.billetterie.entity.WorkshopType

@param org.montrealjug.billetterie.ui.PresentationActivity activity
@param Long eventId
@param String errorMessage
@param WorkshopType workshopType = null
@param Integer minVolunteers = null
@param Integer minAge = null
@param Integer maxAge = null
@param String imageUrl = null
<%-- the English description (the English title is `activity.titleEn()`); null: none yet --%>
@param String descriptionEn = null
<%-- its French / English split was guessed from the old « Français / English » texts: to check --%>
@param boolean translationToCheck = false

@template.layouts.admin_layout(
title = (activity != null ? "Update" : "Create") + " Activity",
content = @`
<div class="flex flex-col items-center justify-center">
    <div class="bg-white p-4 md:p-8 md:rounded md:shadow-md w-full max-w-xl">
        @if(errorMessage != null)
            <div class="mb-4 bg-red-100 border border-red-400 text-red-700 px-4 py-3 rounded">
                <p class="font-semibold">Error</p>
                <p>${errorMessage}</p>
            </div>
        @endif
        @if(errorMessage == null)
        <form action="/admin/events/${eventId}/activities${activity != null ? "/" + activity.id() : ""}" method="POST">
            @if(translationToCheck)
                <div class="mb-4 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900" data-translation-to-check>
                    ⚠ <b>To check:</b> the French and English texts were split automatically from the old « Français / English » text. Check both, then save.
                </div>
            @endif
            <%-- one title and one description per language: the public pages show the ones of their language --%>
            <div class="mb-4 grid gap-3 md:grid-cols-2">
                <div>
                    <label for="title" class="block text-gray-700 font-medium mb-2">🇫🇷 Titre</label>
                    <input type="text" id="title" name="title" required value="${activity!=null ? activity.title() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="titleEn" class="block text-gray-700 font-medium mb-2">🇬🇧 Title <span class="font-normal text-gray-500 text-sm">(optional)</span></label>
                    <input type="text" id="titleEn" name="titleEn" value="${activity != null && activity.titleEn() != null ? activity.titleEn() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>
            <div class="mb-4">
                <label for="description" class="block text-gray-700 font-medium mb-2">🇫🇷 Description</label>
                <textarea id="description" name="description" rows="4" required
                          class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">${activity != null ? activity.description() : ""}</textarea>
            </div>
            <div class="mb-4">
                <label for="descriptionEn" class="block text-gray-700 font-medium mb-2">🇬🇧 Description <span class="font-normal text-gray-500 text-sm">(optional: else the French one)</span></label>
                <textarea id="descriptionEn" name="descriptionEn" rows="4"
                          class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">${descriptionEn != null ? descriptionEn : ""}</textarea>
            </div>
            <!-- Date Picker -->
            <div class="mb-4">
                <label for="time" class="block text-gray-700 font-medium mb-2">Activity Time</label>
                <input type="time" id="time" name="time" required value="${activity!=null ? activity.time().toString() : ""}"
                       class="border border-gray-300 rounded-md px-4 py-2 focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <!-- Max Participants Input -->
            <div class="mb-4">
                <label for="maxParticipants" class="block text-gray-700 font-medium mb-2">Max Participants</label>
                <input type="number" id="maxParticipants" name="maxParticipants" required min="1"
                       value="${activity != null ? activity.maxParticipants() : 0}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>

            <!-- Max Waiting Queue Input -->
            <div class="mb-4">
                <label for="maxWaitingQueue" class="block text-gray-700 font-medium mb-2">Max Waiting Queue</label>
                <input type="number" id="maxWaitingQueue" name="maxWaitingQueue" required min="0"
                       value="${activity != null ? activity.maxWaitingQueue() : 0}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <%-- volunteers needed: the kind of workshop sets the default minimum --%>
            <div class="mb-4 grid gap-4 sm:grid-cols-2">
                <div>
                    <label for="workshopType" class="block text-gray-700 font-medium mb-2">Workshop type</label>
                    <select id="workshopType" name="workshopType"
                            class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                        <option value="" selected="${workshopType == null}">Recognized from the title</option>
                        @for(WorkshopType type : WorkshopType.values())
                            <option value="${type.name()}" selected="${type == workshopType}">${type.label()} — ${type.defaultMinVolunteers()} volunteers, ${type.minAge()}-${type.maxAge()} years</option>
                        @endfor
                    </select>
                </div>
                <div>
                    <label for="minVolunteers" class="block text-gray-700 font-medium mb-2">Minimum volunteers</label>
                    <input type="number" id="minVolunteers" name="minVolunteers" min="0" placeholder="Default of the type"
                           value="${minVolunteers != null ? minVolunteers.toString() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>
            <%-- the ages of the children: empty, the ones of the workshop type (shown); checked when a parent registers a child --%>
            <div class="mb-4 grid gap-4 sm:grid-cols-2" data-ages>
                <div>
                    <label for="minAge" class="block text-gray-700 font-medium mb-2">Minimum age</label>
                    <input type="number" id="minAge" name="minAge" min="0" max="18" placeholder="Default of the type"
                           value="${minAge != null ? minAge.toString() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="maxAge" class="block text-gray-700 font-medium mb-2">Maximum age</label>
                    <input type="number" id="maxAge" name="maxAge" min="0" max="18" placeholder="Default of the type"
                           value="${maxAge != null ? maxAge.toString() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>
            <%-- an image chosen by an admin, instead of the one of the site --%>
            <div class="mb-4">
                <label for="imageUrl" class="block text-gray-700 font-medium mb-2">Image <span class="font-normal text-gray-500 text-sm">(https address; empty: the image of the site)</span></label>
                <input type="url" id="imageUrl" name="imageUrl" maxlength="500" value="${imageUrl}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <!-- Submit Button -->
            <div class="flex justify-center gap-2">
                <button type="submit"
                        class="bg-blue-500 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                    ${activity != null ? "Update" : "Create"} Activity
                </button>
                <button type="button"
                        class="bg-red-500 text-white font-medium px-4 py-2 rounded-md hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300"
                        onclick="window.location.href = '/admin/events';">Cancel</button>
            </div>
        </form>
        @endif
    </div>
</div>
`)
