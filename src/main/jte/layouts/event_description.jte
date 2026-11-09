@param String description

<%-- the description of the event (html from markdown), on the public pages: always visible, readable; one tab per
     language when it has a "[English]" part. Once per page (ids). --%>
    <%-- the description must be read by the parents: always visible, readable --%>
    <div class="bg-white rounded-lg border-l-4 border-d4k-orange shadow-sm">
        <%-- language tabs, shown by the script below when the description has a "[English]" part --%>
        <div id="description-tabs" class="hidden gap-1 px-4 pt-3 md:px-6 border-b border-gray-200" role="tablist">
            <button type="button" role="tab" data-description-lang="fr" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">Français</button>
            <button type="button" role="tab" data-description-lang="en" class="px-3 py-1.5 text-sm font-semibold border-b-2 -mb-px">English</button>
        </div>
        <div id="event-description" class="event-description p-4 md:p-6 text-gray-800 leading-relaxed">
            $unsafe{description}
        </div>
    </div>
<script>
    // the description is written in French, then in English after a "[English]" paragraph: one tab per language
    (function () {
        const description = document.getElementById("event-description");
        const tabs = document.getElementById("description-tabs");
        if (!description || !tabs) return;
        // the empty paragraphs (a "&nbsp;" line used as a spacer) only make holes
        Array.from(description.querySelectorAll("p")).forEach(p => {
            if (!p.textContent.trim() && !p.querySelector("img")) p.remove();
        });
        const blocks = Array.from(description.children);
        const ENGLISH = /^\[\s*(english|anglais)\s*\]/i;
        const FRENCH = /^\[\s*(fran[cç]ais|french)\s*\]/i;
        const marker = (element, pattern) => pattern.test(element.textContent.trim());
        // the marker ("[English] English version") is replaced by the tabs: remove it, keep the text that follows
        function removeMarker(element) {
            const first = element.firstElementChild;
            if (first && /^\[/.test(first.textContent.trim()) && element.textContent.trim().startsWith(first.textContent.trim())) {
                first.remove();
                // the line breaks after the marker ("<br />" typed, and the one of the end of the line): no blank line
                while (element.firstChild && (element.firstChild.nodeName === "BR" || (element.firstChild.nodeType === Node.TEXT_NODE && !element.firstChild.textContent.trim()))) {
                    element.firstChild.remove();
                }
            }
            if (!element.textContent.trim()) element.remove();
        }
        const englishStart = blocks.findIndex(element => marker(element, ENGLISH));
        if (englishStart <= 0) return; // no English part: everything stays visible
        const parts = { fr: document.createElement("div"), en: document.createElement("div") };
        blocks.forEach((element, index) => {
            (index < englishStart ? parts.fr : parts.en).appendChild(element);
            if (index === englishStart || marker(element, FRENCH)) removeMarker(element);
        });
        description.append(parts.fr, parts.en);
        const buttons = tabs.querySelectorAll("[data-description-lang]");
        function show(lang) {
            // the workshop titles "Français / English" follow the tab (see `bilingual_text.jte`)
            document.documentElement.dataset.showLang = lang;
            parts.fr.hidden = lang !== "fr";
            parts.en.hidden = lang !== "en";
            buttons.forEach(button => {
                const active = button.dataset.descriptionLang === lang;
                button.setAttribute("aria-selected", active);
                button.classList.toggle("border-d4k-orange", active);
                button.classList.toggle("text-d4k-orange", active);
                button.classList.toggle("border-transparent", !active);
                button.classList.toggle("text-gray-500", !active);
            });
            try { localStorage.setItem("description-lang", lang); } catch (e) { /* private mode */ }
        }
        buttons.forEach(button => button.addEventListener("click", () => show(button.dataset.descriptionLang)));
        let initial = null;
        try { initial = localStorage.getItem("description-lang"); } catch (e) { /* private mode */ }
        show(initial === "fr" || initial === "en" ? initial : (navigator.language || "fr").toLowerCase().startsWith("en") ? "en" : "fr");
        tabs.classList.remove("hidden");
        tabs.classList.add("flex");
    })();
</script>
