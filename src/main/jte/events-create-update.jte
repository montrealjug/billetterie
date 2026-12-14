@import org.montrealjug.billetterie.ui.PresentationEvent

@param PresentationEvent event

@param String errorMessage
<%-- Create Event: the number of default workshops (Events › Defaults) the new event can get --%>
@param int defaultWorkshops = 0
<%-- the English title and description of the event (null: none yet) --%>
@param String titleEn = null
@param String descriptionEn = null
<%-- its French / English split was guessed from the old « Français / English » texts: to check --%>
@param boolean translationToCheck = false

@template.layouts.admin_layout(
title = (event != null ? "Update" : "Create") + " Event",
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
        <form action="/admin/events${event != null ? "/" + event.id() : ""}" method="POST">
            <div class="mb-4 flex items-center">
                @if(event==null )
                    <input type="checkbox" id="active" name="active" disabled
                           class="w-5 h-5 text-blue-500 border-gray-300 rounded focus:ring focus:ring-blue-300">
                @elseif(event.active())
                    <input type="checkbox" id="active" name="active" checked
                           class="w-5 h-5 text-blue-500 border-gray-300 rounded focus:ring focus:ring-blue-300">
                @else
                    <input type="checkbox" id="active" name="active"
                           class="w-5 h-5 text-blue-500 border-gray-300 rounded focus:ring focus:ring-blue-300">
                @endif
                <label for="active" class="ml-2 text-gray-700 font-medium">Active</label>
            </div>
            @if(translationToCheck)
                <div class="mb-4 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900" data-translation-to-check>
                    ⚠ <b>To check:</b> the French and English texts were split automatically from the old « Français / English » text. Check both, then save.
                </div>
            @endif
            <%-- the title, one per language: the public pages show the one of their language --%>
            <div class="mb-4 grid gap-3 md:grid-cols-2">
                <div>
                    <label for="title" class="block text-gray-700 font-medium mb-2">🇫🇷 Titre</label>
                    <input type="text" id="title" name="title" required value="${event!=null ? event.title() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="titleEn" class="block text-gray-700 font-medium mb-2">🇬🇧 Title <span class="font-normal text-gray-500 text-sm">(optional)</span></label>
                    <input type="text" id="titleEn" name="titleEn" value="${titleEn != null ? titleEn : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>
            <%-- the description, one tab per language: the public pages show the one of their language --%>
            !{var descriptionFr = event != null ? event.description() : ""; }
            <div class="mb-4">
                <span class="block text-gray-700 font-medium mb-2">Description <span class="font-normal text-gray-500 text-sm">(Markdown: **bold**, 1. a numbered rule, ### a title)</span></span>
                <div class="rounded-md border border-gray-300">
                    <div class="flex gap-1 px-3 pt-2 border-b border-gray-200" role="tablist">
                        <button type="button" role="tab" data-text-lang="fr" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">🇫🇷 Français</button>
                        <button type="button" role="tab" data-text-lang="en" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">🇬🇧 English</button>
                    </div>
                    <textarea id="descriptionFr" name="descriptionFr" rows="12" required aria-label="Description en français" data-text-panel="fr"
                              class="block w-full px-4 py-2 border-0 rounded-b-md focus:ring focus:ring-blue-300 focus:outline-none">${descriptionFr}</textarea>
                    <textarea id="descriptionEn" name="descriptionEn" rows="12" aria-label="English description" data-text-panel="en"
                              class="hidden block w-full px-4 py-2 border-0 rounded-b-md focus:ring focus:ring-blue-300 focus:outline-none">${descriptionEn != null ? descriptionEn : ""}</textarea>
                </div>
                <p class="mt-1 text-xs text-gray-500">The English tab is optional: without it, the English pages show the French text.</p>
            </div>
            <!-- Location Input -->
            <div class="mb-4">
                <label for="location" class="block text-gray-700 font-medium mb-2">Location</label>
                <input type="text" id="location" name="location" value="${event!=null ? event.location() : ""}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <!-- Date Picker -->
            <div class="mb-4">
                <label for="date" class="block text-gray-700 font-medium mb-2">Event Date</label>
                <input type="date" id="date" name="date" required value="${event!=null ? event.date().toString() : ""}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            @if(event == null)
                <%-- the default workshops, created on the date of the event --%>
                <div class="mb-4 rounded-md border border-gray-200 bg-gray-50 p-3">
                    @if(defaultWorkshops > 0)
                        <label class="flex items-center gap-2 cursor-pointer">
                            <input type="checkbox" name="withDefaultWorkshops" value="true" checked
                                   class="w-5 h-5 border-gray-300 rounded focus:ring focus:ring-blue-300">
                            <span class="text-gray-700 font-medium">Add the ${defaultWorkshops} default workshops</span>
                        </label>
                        <p class="mt-1 ml-7 text-xs text-gray-500">Change them in <a href="/admin/defaults" class="text-blue-600 hover:underline">⚙ Defaults</a>; the event's workshops can still be edited after.</p>
                    @else
                        <p class="text-sm text-gray-600">No default workshop: add them one by one after, or prepare them in <a href="/admin/defaults" class="text-blue-600 hover:underline">⚙ Defaults</a>.</p>
                    @endif
                </div>
            @endif
            <!-- Submit Button -->
            <div class="flex justify-center gap-2">
                <button type="submit"
                        class="bg-blue-500 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                    ${event != null ? "Update" : "Create"} Event
                </button>
                <button type="button"
                        class="bg-red-500 text-white font-medium px-4 py-2 rounded-md hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300"
                        onclick="window.location.href = '/admin/events';">Cancel</button>
            </div>
        </form>
        @endif
    </div>
</div>
<script>
    // one tab per language; the French text left empty brings its tab back
    (() => {
        const tabs = document.querySelectorAll("[data-text-lang]");
        if (!tabs.length) return;
        function showLang(lang) {
            document.querySelectorAll("[data-text-panel]").forEach(panel => panel.classList.toggle("hidden", panel.dataset.textPanel !== lang));
            tabs.forEach(tab => {
                const active = tab.dataset.textLang === lang;
                tab.setAttribute("aria-selected", active);
                tab.classList.toggle("border-blue-500", active);
                tab.classList.toggle("text-blue-700", active);
                tab.classList.toggle("border-transparent", !active);
                tab.classList.toggle("text-gray-500", !active);
            });
        }
        tabs.forEach(tab => tab.addEventListener("click", () => showLang(tab.dataset.textLang)));
        document.getElementById("descriptionFr").addEventListener("invalid", () => showLang("fr"));
        showLang("fr");
    })();
</script>
`)
