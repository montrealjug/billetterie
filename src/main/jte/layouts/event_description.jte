@param String description

<%-- the description of the event (html from markdown), on the public pages: always visible, readable; one tab per
     language when it has a "[English]" part. Once per page (ids). --%>
    <%-- the description must be read by the parents: always visible, readable --%>
    <div class="bg-white rounded-lg border-l-4 border-d4k-orange shadow-sm">
        <div id="event-description" class="event-description p-4 md:p-6 text-gray-800 leading-relaxed">
            $unsafe{description}
        </div>
    </div>
<script>
    // the description is written in French, then in English after a "[English]" paragraph: one tab per language
    (function () {
        const description = document.getElementById("event-description");
        if (!description) return;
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
        // the language of the page (see I18n): only its part
        const lang = document.documentElement.lang === "en" ? "en" : "fr";
        parts.fr.hidden = lang !== "fr";
        parts.en.hidden = lang !== "en";
    })();
</script>
