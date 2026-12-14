@import java.util.List
@import org.montrealjug.billetterie.ui.PresentationBookerWithParticipants
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.ActivityParticipant
@import org.montrealjug.billetterie.ui.BookersController

@param List<PresentationBookerWithParticipants> bookerList
@param List<Event> allEvents
@param Event activeEvent = null
@param boolean activeEventOnly = false
@param boolean noShowOnly = false
@param boolean blacklistedOnly = false
<%-- the bookers who left their email for the active event but have no child registered to it --%>
@param boolean withoutChildOnly = false
@param java.util.Set<String> withoutChildEmails = java.util.Set.of()
@param java.util.Set<String> blacklistedEmails = java.util.Set.of()
@param java.util.Set<String> unsubscribedEmails = java.util.Set.of()
<%-- number of open alerts (reported by the volunteers) of each booker: one ⚠️ each --%>
@param java.util.Map<String, Long> openAlerts = java.util.Map.of()
<%-- the emails of the sending popups (subject and body), with the active event's values --%>
<%-- the sendings to the parents for the active event, numbered as on the Events page (④ and ⑥ are sent from the event) --%>
@param org.montrealjug.billetterie.ui.BookersController.ParentSendings sendings
@param int throttlePerMinute = 50

@template.layouts.admin_layout(title = "Booker List",content = @`

<%-- the page fills the screen height: header and search stay visible, only the booker list scrolls --%>
<div class="md:flex-1 md:min-h-0 flex flex-col items-center">

    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl md:flex-1 md:min-h-0 flex flex-col">
        <%-- compact toolbar: count + filters on the left, actions on the right, search below --%>
        <div class="shrink-0 mb-3">
          <div class="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
            <div class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
            <p class="font-semibold">${bookerList.size()} bookers@if(activeEventOnly || noShowOnly || blacklistedOnly || withoutChildOnly) (filtered)@endif <span class="font-normal text-gray-500">· newest first</span></p>
            <form method="GET" action="/admin/bookers" class="flex flex-wrap gap-x-4 gap-y-1">
                <label class="flex items-center gap-1">
                    <input type="checkbox" name="activeEventOnly" value="true" checked="${activeEventOnly}" onchange="this.form.submit()">
                    Active event only@if(activeEvent != null) (${activeEvent.getTitle()})@endif
                </label>
                <label class="flex items-center gap-1" title="Bookers with at least one child with a seat to an event that already took place, but none of their children were checked in">
                    <input type="checkbox" name="noShowOnly" value="true" checked="${noShowOnly}" onchange="this.form.submit()">
                    Registered, but never came (no check-in)
                </label>
                <label class="flex items-center gap-1" title="Bookers who left their email since the previous event, but have no child registered to the active event">
                    <input type="checkbox" name="withoutChildOnly" value="true" checked="${withoutChildOnly}" onchange="this.form.submit()">
                    <span class="px-1.5 rounded bg-amber-100 text-amber-900 border border-amber-300 font-medium">🚸 No child registered</span> only (${withoutChildEmails.size()})
                </label>
                <label class="flex items-center gap-1" title="Bookers who can't register children anymore">
                    <input type="checkbox" name="blacklistedOnly" value="true" checked="${blacklistedOnly}" onchange="this.form.submit()">
                    ⚫ Blacklisted only
                </label>
                <noscript><button type="submit" class="underline">Apply</button></noscript>
            </form>
            @if(activeEventOnly && activeEvent == null)
                <p class="text-red-500">There is no active event.</p>
            @endif
            </div>
            <div class="flex flex-wrap gap-2 text-sm">
                <a href="/admin/bookers/add-booker"
                   class="bg-green-500 text-white font-medium px-3 py-1.5 rounded hover:bg-green-600 focus:outline-none focus:ring focus:ring-green-300">
                    Add booker
                </a>
                <%-- in the order of the workflow, from left to right (④ Confirm and ⑥ Feedback: on the event, Events page) --%>
                <button type="button" onclick="openBookersEmail('neverSeated')" data-never-seated-count="${sendings.neverSeated()}"
                   title="① When the registrations open, before ②: the bookers whose children never got a seat (always on a waiting list, or never registered). Once per booker: ${sendings.contactedFirst()} already contacted"
                   class="bg-orange-500 text-white font-medium px-3 py-1.5 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-300">
                    ① Contact first the bookers who never got a seat (${sendings.neverSeated()})
                </button>
                <button type="button" onclick="openBookersEmail('promotion')"
                   title="② Right after ①: every booker with a confirmed email, but the ones already contacted with ①"
                   class="bg-orange-500 text-white font-medium px-3 py-1.5 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-300">
                    ② Contact all bookers for the active event, but ① (${sendings.promotion()})
                </button>
                <button type="button" onclick="openBookersEmail('noParticipants')"
                   title="③ About a week later: the bookers who left their email but registered no child"
                   class="bg-amber-500 text-white font-medium px-3 py-1.5 rounded hover:bg-amber-600 focus:outline-none focus:ring focus:ring-amber-300">
                    ③ Contact the 🚸 bookers without child (${sendings.withoutChild()})
                </button>
                <button type="button" onclick="openBookersEmail('participants')"
                   title="⑤ The day before (after ④ Confirm, on the Events page): the list of children and the QR code"
                   class="bg-red-500 text-white font-medium px-3 py-1.5 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                    ⑤ Send the last reminder (${sendings.lastReminder()})
                </button>
            </div>
          </div>
            <!-- Search: filters the list on booker name / email and children names -->
            <div class="w-full mt-3 flex items-center gap-3">
                <input type="search" id="booker-search"
                       placeholder="Search a booker or a child (name, email)…"
                       aria-label="Search bookers"
                       class="flex-1 bg-white border border-gray-300 rounded px-3 py-1.5 text-sm focus:outline-none focus:ring focus:ring-blue-300">
                <p class="shrink-0 text-xs text-gray-500 hidden" id="booker-search-count"></p>
            </div>
        </div>

        <%-- dense list: one row per booker (name/email | registrations | edit) --%>
        <div class="md:flex-1 md:min-h-0 md:overflow-y-auto md:pr-2 border-t border-gray-200" id="booker-list">
        <div class="hidden md:grid grid-cols-[16rem_minmax(0,1fr)_auto] gap-4 px-2 py-1 text-xs font-semibold text-gray-500 uppercase sticky top-0 bg-white border-b border-gray-200 z-10">
            <span>Booker</span><span>Registrations</span><span class="w-10"></span>
        </div>
        <p class="text-sm text-gray-500 hidden px-2 py-2" id="booker-search-empty">No booker matches this search.</p>
        @for(PresentationBookerWithParticipants booker: bookerList)
            !{var participants = booker.participants(); }
            !{var childrenNames = participants.values().stream().flatMap(List::stream)
                .map(ap -> ap.getParticipant().getFirstName() + " " + ap.getParticipant().getLastName())
                .distinct().collect(java.util.stream.Collectors.joining(" ")); }
            !{var checkInStats = BookersController.checkInStats(booker); }
            <div class="grid grid-cols-1 md:grid-cols-[16rem_minmax(0,1fr)_auto] gap-x-4 gap-y-1 items-start px-2 py-1.5 border-b border-gray-200 hover:bg-gray-50"
                 data-booker="${booker.firstName()} ${booker.lastName()} ${booker.email()} ${childrenNames}"
                 data-checked-in="${checkInStats.checkedIn()}" data-not-checked-in="${checkInStats.notCheckedIn()}">
                <div class="min-w-0">
                    !{var blacklisted = blacklistedEmails.contains(booker.email()); }
                    !{var alerts = openAlerts.getOrDefault(booker.email(), 0L); }
                    <p class="text-sm font-medium truncate">
                        @if(blacklisted)<span title="Blacklisted: can't register children">⚫</span> @endif${booker.firstName() + " " + booker.lastName()}
                        @if(unsubscribedEmails.contains(booker.email()))
                            <span class="ml-1" title="Unsubscribed from the announcements (they still receive the emails about their children's registrations)">🔕</span>
                        @endif
                        @if(withoutChildEmails.contains(booker.email()))
                            <%-- left their email for the active event, but no child registered to it --%>
                            <span class="ml-1 px-1.5 rounded bg-amber-100 text-amber-900 border border-amber-300 text-xs font-semibold"
                                  title="Left their email for the active event, but no child registered to it">🚸 No child</span>
                        @endif
                        @if(alerts > 0)
                            <button type="button" data-booker-notes="${booker.email()}" data-booker-name="${booker.firstName()} ${booker.lastName()}"
                                    title="${alerts} open alert(s) reported by the volunteers" class="ml-1 hover:underline">${"⚠️".repeat((int) Math.min(alerts, 5))}</button>
                        @endif
                    </p>
                    <p class="text-xs text-gray-500 truncate" title="${booker.email()}">${booker.email()}</p>
                    <%-- attendance to past events: helps spotting no-shows --%>
                    @if(checkInStats.checkedIn() + checkInStats.notCheckedIn() > 0)
                        <p class="flex flex-wrap gap-1 mt-0.5 text-xs" title="Past events only. Not checked in = had a seat but was not checked in (waiting list excluded).">
                            <span class="px-1.5 rounded bg-green-100 text-green-800">${checkInStats.checkedIn()} checked in</span>
                            <span class="px-1.5 rounded ${checkInStats.notCheckedIn() > 0 ? "bg-red-100 text-red-800" : "bg-gray-100 text-gray-500"}">${checkInStats.notCheckedIn()} not checked in</span>
                        </p>
                    @endif
                </div>

                <ul class="min-w-0 text-xs space-y-0.5">
                    @for(Event event: allEvents)
                        @if(participants.get(event) != null)
                            @for(ActivityParticipant participant : participants.get(event))
                                <li class="flex items-center gap-2 min-w-0">
                                    <span class="shrink-0 px-1.5 rounded bg-gray-100 text-gray-600 tabular-nums" title="${event.getTitle()}">${event.getDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yy"))}</span>
                                    <span class="shrink-0 font-medium">${participant.getParticipant().getFirstName()} ${participant.getParticipant().getLastName()}</span>
                                    <span class="min-w-0 flex-1 truncate text-gray-500" title="${participant.getActivity().getTitle()}">${participant.getActivity().getTitle()}</span>
                                    @if(participant.getCheckInTime() != null)
                                        <span class="shrink-0 bg-green-100 text-green-800 px-2 rounded">checked in</span>
                                    @elseif(BookersController.isWaiting(participant))
                                        <span class="shrink-0 bg-yellow-100 text-yellow-800 px-2 rounded">waiting list</span>
                                    @else
                                        <span class="shrink-0 bg-gray-200 text-gray-700 px-2 rounded">not checked in</span>
                                    @endif
                                </li>
                            @endfor
                        @endif
                    @endfor
                    @if(childrenNames.isEmpty())
                        <li class="text-gray-400 italic">No registrations</li>
                    @endif
                </ul>

                <div class="flex gap-1.5 justify-self-start md:justify-self-end">
                    <a href="/admin/bookers/${booker.email()}"
                       class="bg-blue-500 text-white text-xs px-2.5 py-1 rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                        Edit
                    </a>
                    <button type="button" data-blacklist="${booker.email()}" data-blacklisted="${blacklisted}"
                            data-booker-name="${booker.firstName()} ${booker.lastName()}"
                            class="text-xs px-2.5 py-1 rounded focus:outline-none focus:ring ${blacklisted ? "bg-gray-200 text-gray-800 hover:bg-gray-300" : "bg-gray-800 text-white hover:bg-black"}">
                        ${blacklisted ? "Unblacklist" : "Blacklist"}
                    </button>
                </div>
            </div>
        @endfor
        </div>
    </div>
</div>

@template.layouts.volunteer_note_script()
<%-- the emails sent from this page (see openBookersEmail) --%>
<div hidden id="bookers-email-data" data-promotion-count="${sendings.promotion()}" data-promotion-no-show-count="${sendings.promotionNoShows()}" data-contacted-first-count="${sendings.contactedFirst()}"
     data-without-child-count="${sendings.withoutChild()}" data-last-reminder-count="${sendings.lastReminder()}"></div>
<textarea hidden id="bookers-email-default-promotion-subject">${sendings.promotionTexts().subject()}</textarea>
<textarea hidden id="bookers-email-default-promotion-body">${sendings.promotionTexts().body()}</textarea>
<textarea hidden id="bookers-email-default-participants-subject">${sendings.lastReminderTexts().subject()}</textarea>
<textarea hidden id="bookers-email-default-participants-body">${sendings.lastReminderTexts().body()}</textarea>
<textarea hidden id="bookers-email-default-noParticipants-subject">${sendings.withoutChildTexts().subject()}</textarea>
<textarea hidden id="bookers-email-default-noParticipants-body">${sendings.withoutChildTexts().body()}</textarea>
<div id="bookers-email-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded shadow-lg w-full max-w-2xl max-h-[92vh] overflow-y-auto p-4 space-y-3">
        <h2 class="text-lg font-semibold text-gray-800" id="bookers-email-title"></h2>
        <p class="text-sm text-gray-600" id="bookers-email-recipients"></p>
        <label id="bookers-email-no-shows-row" class="flex items-center gap-2 text-sm cursor-pointer select-none">
            <input type="checkbox" id="bookers-email-no-shows" class="h-4 w-4 cursor-pointer" checked>
            <span>Include the bookers registered but who never came (no check-in)</span>
        </label>
        <div>
            <label for="bookers-email-subject" class="block text-sm text-gray-700 mb-1">Subject</label>
            <input type="text" id="bookers-email-subject"
                   class="w-full border border-gray-300 rounded px-3 py-2 text-sm focus:outline-none focus:ring focus:ring-blue-300">
        </div>
        <div>
            <label for="bookers-email-body" class="block text-sm text-gray-700 mb-1">Email</label>
            <textarea id="bookers-email-body" rows="14"
                      class="w-full border border-gray-300 rounded px-3 py-2 text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300"></textarea>
            <p class="text-xs text-gray-500">{firstName}, {link}, the lists of children... are replaced for each booker. The default email is edited in the Emails page.</p>
        </div>
        <label class="flex items-center gap-2 text-sm cursor-pointer select-none">
            <input type="checkbox" id="bookers-email-throttled" class="h-4 w-4 cursor-pointer">
            <span>Send gradually (${throttlePerMinute} emails per minute at most), to stay under the limits of the email provider</span>
        </label>
        <p class="text-sm hidden" id="bookers-email-message"></p>
        <div class="flex justify-end gap-2">
            <button type="button" onclick="closeBookersEmail()" class="bg-gray-200 text-gray-800 px-3 py-1.5 rounded hover:bg-gray-300">Close</button>
            <button type="button" id="bookers-email-send" onclick="sendBookersEmail()"
                    class="bg-red-500 text-white px-3 py-1.5 rounded hover:bg-red-600">Send</button>
        </div>
    </div>
</div>

<%-- notes of the volunteers about the booker's children --%>
<div id="booker-notes-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded-lg shadow-md p-4 md:p-6 w-full max-w-lg max-h-full overflow-y-auto">
        <h2 class="text-lg font-semibold text-gray-800" id="booker-notes-title"></h2>
        <ul id="booker-notes-list" class="mt-2 space-y-2 text-sm"></ul>
        <div class="flex justify-end mt-4">
            <button type="button" onclick="closeBookerNotes()"
                    class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Close</button>
        </div>
    </div>
</div>
`)

<script>
    // --- blacklist: the booker can't register children anymore ------------------------------
    document.querySelectorAll("[data-blacklist]").forEach(button => {
        button.addEventListener("click", async () => {
            const blacklist = button.dataset.blacklisted !== "true";
            const question = blacklist
                ? "Blacklist " + button.dataset.bookerName + "? They won't be able to register children anymore."
                : "Remove " + button.dataset.bookerName + " from the blacklist?";
            if (!confirm(question)) return;
            button.disabled = true;
            const response = await fetch("/admin/bookers/" + encodeURIComponent(button.dataset.blacklist) + "/blacklist", {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ blacklisted: blacklist }),
            });
            if (response.ok) {
                window.location.reload();
            } else {
                button.disabled = false;
                alert("The blacklist could not be changed.");
            }
        });
    });

    // --- notes of the volunteers (⚠️): read them, mark the alerts as handled ---------------------
    let bookerNotesChanged = false;

    function closeBookerNotes() {
        const modal = document.getElementById("booker-notes-modal");
        modal.classList.add("hidden");
        modal.classList.remove("flex");
        if (bookerNotesChanged) window.location.reload();
    }

    document.querySelectorAll("[data-booker-notes]").forEach(button => {
        button.addEventListener("click", async () => {
            document.getElementById("booker-notes-title").textContent = "Notes about the children of " + button.dataset.bookerName;
            const list = document.getElementById("booker-notes-list");
            list.replaceChildren();
            const modal = document.getElementById("booker-notes-modal");
            modal.classList.remove("hidden");
            modal.classList.add("flex");
            const response = await fetch("/admin/bookers/" + encodeURIComponent(button.dataset.bookerNotes) + "/notes");
            const notes = response.ok ? await response.json() : [];
            list.replaceChildren(...notes.map(note => renderVolunteerNote(note, () => { bookerNotesChanged = true; })));
        });
    });

    // --- booker search (case and accent insensitive) ---------------------------------------
    (function () {
        const input = document.getElementById("booker-search");
        const count = document.getElementById("booker-search-count");
        const empty = document.getElementById("booker-search-empty");
        const bookers = document.querySelectorAll("[data-booker]");
        const normalize = text => (text || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
        input.addEventListener("input", () => {
            const query = normalize(input.value);
            let shown = 0;
            bookers.forEach(booker => {
                const match = !query || normalize(booker.dataset.booker).includes(query);
                booker.hidden = !match;
                if (match) shown++;
            });
            count.textContent = shown + " / " + bookers.length + " bookers";
            count.classList.toggle("hidden", !query);
            empty.classList.toggle("hidden", shown > 0);
        });
    })();

    // the emails sent from this page: shown (and editable) before sending, as the ones of the Events page
    const BOOKER_EMAILS = {
        promotion: {
            title: "② Contact all bookers for the active event, but the ones of ①",
            recipients: includeNoShows => (includeNoShows ? PROMOTION_COUNT : PROMOTION_COUNT - PROMOTION_NO_SHOW_COUNT)
                + " booker(s): everyone with a confirmed email, but the blacklisted and the 🔕 unsubscribed ones; the 🚸 bookers without child first. "
                + (CONTACTED_FIRST_COUNT > 0
                    ? CONTACTED_FIRST_COUNT + " booker(s) already contacted with ① are skipped (the same email)"
                    : "① not sent yet: the bookers who never got a seat are included"),
            url: "/admin/bookers/contactAllBookers",
            withNoShows: true,
        },
        neverSeated: {
            title: "① Contact first the bookers who never got a seat",
            recipients: () => document.querySelector("[data-never-seated-count]").dataset.neverSeatedCount
                + " booker(s) whose children never got a seat (always on a waiting list, or never registered); the ones who waited on a list first."
                + " Not the blacklisted, the 🔕 unsubscribed nor the unconfirmed emails. Send it before ②: ② will skip them"
                + (CONTACTED_FIRST_COUNT > 0 ? ". " + CONTACTED_FIRST_COUNT + " booker(s) already contacted for this event are skipped" : ""),
            url: "/admin/bookers/contactNeverSeatedBookers",
            withNoShows: false,
            // the same email as « Contact all bookers »
            texts: "promotion",
        },
        participants: {
            title: "⑤ Send the last reminder",
            recipients: () => document.getElementById("bookers-email-data").dataset.lastReminderCount
                + " booker(s) with children registered to the active event (with their list of children and their QR code). Send it the day before",
            url: "/admin/bookers/sendReminderEmail",
            withNoShows: false,
        },
        noParticipants: {
            title: "③ Contact the 🚸 bookers without child",
            recipients: () => document.getElementById("bookers-email-data").dataset.withoutChildCount + " 🚸 booker(s): they left their email since the previous event, but have no child registered to the active event (not the blacklisted nor the 🔕 unsubscribed ones)",
            url: "/admin/bookers/sendNoParticipantReminderEmail",
            withNoShows: false,
        },
    };
    const PROMOTION_COUNT = Number(document.getElementById("bookers-email-data").dataset.promotionCount);
    const PROMOTION_NO_SHOW_COUNT = Number(document.getElementById("bookers-email-data").dataset.promotionNoShowCount);
    const CONTACTED_FIRST_COUNT = Number(document.getElementById("bookers-email-data").dataset.contactedFirstCount);
    const bookersEmailModal = document.getElementById("bookers-email-modal");
    let currentBookersEmail = null;

    function openBookersEmail(key) {
        currentBookersEmail = { key, ...BOOKER_EMAILS[key] };
        document.getElementById("bookers-email-title").textContent = currentBookersEmail.title;
        const texts = currentBookersEmail.texts || key;
        document.getElementById("bookers-email-subject").value = document.getElementById("bookers-email-default-" + texts + "-subject").value;
        document.getElementById("bookers-email-body").value = document.getElementById("bookers-email-default-" + texts + "-body").value;
        document.getElementById("bookers-email-no-shows-row").hidden = !currentBookersEmail.withNoShows;
        document.getElementById("bookers-email-no-shows").checked = true;
        document.getElementById("bookers-email-throttled").checked = false;
        updateBookersRecipients();
        const message = document.getElementById("bookers-email-message");
        message.className = "text-sm hidden";
        document.getElementById("bookers-email-send").disabled = false;
        bookersEmailModal.classList.replace("hidden", "flex");
    }

    function updateBookersRecipients() {
        document.getElementById("bookers-email-recipients").textContent =
            currentBookersEmail.recipients(document.getElementById("bookers-email-no-shows").checked);
    }
    document.getElementById("bookers-email-no-shows").addEventListener("change", updateBookersRecipients);

    function closeBookersEmail() {
        bookersEmailModal.classList.replace("flex", "hidden");
    }

    async function sendBookersEmail() {
        const message = document.getElementById("bookers-email-message");
        const send = document.getElementById("bookers-email-send");
        const subject = document.getElementById("bookers-email-subject").value.trim();
        const body = document.getElementById("bookers-email-body").value;
        if (!subject || !body.trim()) {
            message.textContent = "Subject and message are required.";
            message.className = "text-sm text-red-600";
            return;
        }
        send.disabled = true;
        const response = await fetch(currentBookersEmail.url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                subject,
                body,
                throttled: document.getElementById("bookers-email-throttled").checked,
                includeNoShows: document.getElementById("bookers-email-no-shows").checked,
            }),
        });
        const result = await response.json().catch(() => ({}));
        if (response.status === 201) {
            message.textContent = result.count + " email(s) on their way"
                + (document.getElementById("bookers-email-throttled").checked ? ", sent gradually" : "") + ".";
            message.className = "text-sm text-green-700";
        } else {
            message.textContent = result.message || "The emails could not be sent. Please try again.";
            message.className = "text-sm text-red-600";
            send.disabled = false;
        }
    }
</script>
