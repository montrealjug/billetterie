@import org.montrealjug.billetterie.entity.DefaultWorkshop
@import org.montrealjug.billetterie.entity.WorkshopType
@import org.montrealjug.billetterie.service.DefaultWorkshopService.Form

@param DefaultWorkshop workshop = null
<%-- after an invalid form: what was typed, and why it was refused --%>
@param Form form = null
@param Long workshopId = null
@param String errorMessage = null

!{var id = workshop != null ? workshop.getId() : workshopId; }
!{var titleFr = form != null ? form.titleFr() : workshop != null ? workshop.getTitleFr() : ""; }
!{var titleEn = form != null ? form.titleEn() : workshop != null ? workshop.getTitleEn() : ""; }
!{var descriptionFr = form != null ? form.descriptionFr() : workshop != null ? workshop.getDescriptionFr() : ""; }
!{var descriptionEn = form != null ? form.descriptionEn() : workshop != null ? workshop.getDescriptionEn() : ""; }
!{var time = form != null ? form.time() : workshop != null ? workshop.getStartTime() : null; }
!{var maxParticipants = form != null ? form.maxParticipants() : workshop != null ? Integer.valueOf(workshop.getMaxParticipants()) : Integer.valueOf(12); }
!{var maxWaitingQueue = form != null ? form.maxWaitingQueue() : workshop != null ? Integer.valueOf(workshop.getMaxWaitingQueue()) : Integer.valueOf(4); }
!{var workshopType = form != null ? form.workshopType() : workshop != null ? workshop.getWorkshopType() : null; }
!{var minVolunteers = form != null ? form.minVolunteers() : workshop != null ? workshop.getMinVolunteers() : null; }
!{var minAge = form != null ? form.minAge() : workshop != null ? workshop.getMinAge() : null; }
!{var maxAge = form != null ? form.maxAge() : workshop != null ? workshop.getMaxAge() : null; }
!{var imageUrl = form != null ? form.imageUrl() : workshop != null ? workshop.getImageUrl() : null; }

@template.layouts.admin_layout(title = (id != null ? "Edit" : "Add") + " a default workshop", content = @`
<div class="flex flex-col items-center">
    <div class="bg-white p-4 md:p-8 md:rounded md:shadow-md w-full max-w-2xl">
        @if(errorMessage != null)
            <div class="mb-4 bg-red-100 border border-red-400 text-red-700 px-4 py-3 rounded">${errorMessage}</div>
        @endif
        <form action="/admin/defaults${id != null ? "/" + id : ""}" method="POST" class="space-y-4">
            <%-- the texts, one tab per language: the public pages show the one of their language tab --%>
            <div class="rounded-md border border-gray-200">
                <div class="flex gap-1 px-3 pt-2 border-b border-gray-200" role="tablist">
                    <button type="button" role="tab" data-text-lang="fr" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">🇫🇷 Français</button>
                    <button type="button" role="tab" data-text-lang="en" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">🇬🇧 English</button>
                </div>
                <div class="p-3 space-y-3" data-text-panel="fr">
                    <div>
                        <label for="titleFr" class="block text-gray-700 font-medium mb-1">Titre</label>
                        <input type="text" id="titleFr" name="titleFr" required maxlength="${DefaultWorkshop.MAX_TITLE}" value="${titleFr}"
                               placeholder="Atelier robotique - 8 à 10 ans"
                               class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                    </div>
                    <div>
                        <label for="descriptionFr" class="block text-gray-700 font-medium mb-1">Description <span class="font-normal text-gray-500 text-sm">(Markdown : **gras**)</span></label>
                        <textarea id="descriptionFr" name="descriptionFr" rows="6" required
                                  class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">${descriptionFr}</textarea>
                    </div>
                </div>
                <div class="p-3 space-y-3 hidden" data-text-panel="en">
                    <div>
                        <label for="titleEn" class="block text-gray-700 font-medium mb-1">Title</label>
                        <input type="text" id="titleEn" name="titleEn" maxlength="${DefaultWorkshop.MAX_TITLE}" value="${titleEn}"
                               placeholder="Robotics Workshop - Ages 8 to 10"
                               class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                    </div>
                    <div>
                        <label for="descriptionEn" class="block text-gray-700 font-medium mb-1">Description <span class="font-normal text-gray-500 text-sm">(Markdown: **bold**)</span></label>
                        <textarea id="descriptionEn" name="descriptionEn" rows="6"
                                  class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">${descriptionEn}</textarea>
                    </div>
                    <p class="text-xs text-gray-500">Optional: without English, the parents see the French text in both tabs.</p>
                </div>
            </div>

            <div class="grid gap-4 sm:grid-cols-3">
                <div>
                    <label for="time" class="block text-gray-700 font-medium mb-1">Time</label>
                    <input type="time" id="time" name="time" required value="${time != null ? time.toString() : ""}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="maxParticipants" class="block text-gray-700 font-medium mb-1">Seats</label>
                    <input type="number" id="maxParticipants" name="maxParticipants" required min="1"
                           value="${maxParticipants != null ? maxParticipants.toString() : ""}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="maxWaitingQueue" class="block text-gray-700 font-medium mb-1">Waiting list</label>
                    <input type="number" id="maxWaitingQueue" name="maxWaitingQueue" required min="0"
                           value="${maxWaitingQueue != null ? maxWaitingQueue.toString() : ""}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>

            <div class="grid gap-4 sm:grid-cols-2">
                <div>
                    <label for="workshopType" class="block text-gray-700 font-medium mb-1">Workshop type</label>
                    <select id="workshopType" name="workshopType"
                            class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                        <option value="" selected="${workshopType == null}">Recognized from the title</option>
                        @for(WorkshopType type : WorkshopType.values())
                            <option value="${type.name()}" selected="${type == workshopType}">${type.label()} — ${type.defaultMinVolunteers()} volunteers, ${type.minAge()}-${type.maxAge()} years</option>
                        @endfor
                    </select>
                </div>
                <div>
                    <label for="minVolunteers" class="block text-gray-700 font-medium mb-1">Minimum volunteers</label>
                    <input type="number" id="minVolunteers" name="minVolunteers" min="0" placeholder="Default of the type"
                           value="${minVolunteers != null ? minVolunteers.toString() : ""}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>

            <%-- the ages of the children: empty, the ones of the workshop type (shown); checked when a parent registers a child --%>
            <div class="grid gap-4 sm:grid-cols-2" data-ages>
                <div>
                    <label for="minAge" class="block text-gray-700 font-medium mb-1">Minimum age</label>
                    <input type="number" id="minAge" name="minAge" min="0" max="18" placeholder="Default of the type"
                           value="${minAge != null ? minAge.toString() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
                <div>
                    <label for="maxAge" class="block text-gray-700 font-medium mb-1">Maximum age</label>
                    <input type="number" id="maxAge" name="maxAge" min="0" max="18" placeholder="Default of the type"
                           value="${maxAge != null ? maxAge.toString() : ""}"
                           class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                </div>
            </div>

            <div>
                <label for="imageUrl" class="block text-gray-700 font-medium mb-1">Image <span class="font-normal text-gray-500 text-sm">(an https address; empty: the image of the site, else the default one)</span></label>
                <div class="flex items-center gap-3">
                    <input type="url" id="imageUrl" name="imageUrl" maxlength="${DefaultWorkshop.MAX_IMAGE_URL}" value="${imageUrl}"
                           placeholder="https://montrealjug.github.io/billetterie/img/activity/…png"
                           class="grow px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                    <img id="image-preview" alt="" class="size-14 shrink-0 rounded object-cover border border-gray-200 ${imageUrl == null || imageUrl.isBlank() ? "hidden" : ""}"
                         src="${imageUrl != null && imageUrl.startsWith("https://") ? imageUrl : ""}">
                </div>
            </div>

            <div class="flex justify-center gap-2 pt-2">
                <button type="submit"
                        class="bg-blue-500 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                    ${id != null ? "Save" : "Add"}
                </button>
                <a href="/admin/defaults"
                   class="bg-gray-200 text-gray-700 font-medium px-4 py-2 rounded-md hover:bg-gray-300 focus:outline-none focus:ring">Cancel</a>
            </div>
        </form>
    </div>
</div>
<script>
    // one tab per language; a required French field left empty brings its tab back
    const tabs = document.querySelectorAll("[data-text-lang]");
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
    document.querySelectorAll("[data-text-panel] [required]").forEach(field =>
        field.addEventListener("invalid", () => showLang(field.closest("[data-text-panel]").dataset.textPanel))
    );
    showLang("fr");

    // the preview of the image address
    const imageUrl = document.getElementById("imageUrl");
    const preview = document.getElementById("image-preview");
    imageUrl.addEventListener("input", () => {
        const url = imageUrl.value.trim();
        preview.classList.toggle("hidden", !url.startsWith("https://"));
        if (url.startsWith("https://")) preview.src = url;
    });
</script>
`)
