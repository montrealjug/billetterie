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
@param java.util.Set<String> blacklistedEmails = java.util.Set.of()
<%-- number of open alerts (reported by the volunteers) of each booker: one ⚠️ each --%>
@param java.util.Map<String, Long> openAlerts = java.util.Map.of()

@template.layouts.admin_layout(title = "Booker List",content = @`

<%-- the page fills the screen height: header and search stay visible, only the booker list scrolls --%>
<div class="md:flex-1 md:min-h-0 flex flex-col items-center">

    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl md:flex-1 md:min-h-0 flex flex-col">
        <%-- compact toolbar: count + filters on the left, actions on the right, search below --%>
        <div class="shrink-0 mb-3">
          <div class="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
            <div class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
            <p class="font-semibold">${bookerList.size()} bookers@if(activeEventOnly || noShowOnly || blacklistedOnly) (filtered)@endif</p>
            <form method="GET" action="/admin/bookers" class="flex flex-wrap gap-x-4 gap-y-1">
                <label class="flex items-center gap-1">
                    <input type="checkbox" name="activeEventOnly" value="true" checked="${activeEventOnly}" onchange="this.form.submit()">
                    Active event only@if(activeEvent != null) (${activeEvent.getTitle()})@endif
                </label>
                <label class="flex items-center gap-1" title="Bookers with at least one child with a seat to an event that already took place, but none of their children were checked in">
                    <input type="checkbox" name="noShowOnly" value="true" checked="${noShowOnly}" onchange="this.form.submit()">
                    Registered, but never came (no check-in)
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
                <button onclick="displayReminderEmailModal('participants')"
                   class="bg-red-500 text-white font-medium px-3 py-1.5 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                    Send reminder to all bookers for active event
                </button>
                <button onclick="displayReminderEmailModal('noParticipants')"
                   class="bg-red-500 text-white font-medium px-3 py-1.5 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                    Contact recent bookers without registrations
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

    // the reminder emails that can be sent from this page
    const REMINDERS = {
        participants: {
            title: "Send Reminder Email",
            question: "Are you sure you want to send a reminder email to all bookers registered for the active event?",
            url: "/admin/bookers/sendReminderEmail",
            successMessage: () => "Successfully triggered reminder emails",
        },
        noParticipants: {
            title: "Contact Recent Bookers",
            question: "Are you sure you want to send an email to all bookers who registered their email since the previous event, but no participant to the active event?",
            url: "/admin/bookers/sendNoParticipantReminderEmail",
            successMessage: (body) => "Successfully triggered " + body.count + " email(s)",
        },
    };
    let currentReminder = null;

    function displayReminderEmailModal(reminderKey) {
        currentReminder = REMINDERS[reminderKey];
        // Create the modal elements
        const modal = document.createElement("div");
        modal.id = "reminder-email-modal";
        modal.className = "fixed inset-0 flex items-center justify-center bg-black/50 z-50";
        @raw
        modal.innerHTML = `
        <div class="bg-white rounded-lg shadow-md p-6 w-96">
            <h2 id="reminder-email-title" class="text-lg font-semibold text-gray-800 mb-4"></h2>
            <p id="reminder-email-question" class="text-gray-800 text-sm mb-4"></p>
            <div id="modal-message" class="text-green-500 text-sm mb-4 hidden"></div>
            <div class="flex justify-end gap-2">
                <button id="reminder-email-cancel" type="button" onclick="closeReminderEmailModal()" class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Cancel</button>
                <button id="reminder-email-send" type="button" onclick="sendReminderEmail()" class="bg-red-500 text-white px-3 py-1 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">Send</button>
            </div>
        </div>
        `;
        @endraw
        modal.querySelector("#reminder-email-title").textContent = currentReminder.title;
        modal.querySelector("#reminder-email-question").textContent = currentReminder.question;
        // add the modal in DOM
        document.body.appendChild(modal);
    }

    function closeReminderEmailModal() {
        const modal = document.getElementById("reminder-email-modal");
        if (modal) {
            modal.remove();
        }
    }

    function showReminderError(message) {
        const modalMessage = document.getElementById("modal-message");
        modalMessage.textContent = message;
        modalMessage.classList.remove("hidden");
        modalMessage.classList.add("text-red-500");
        modalMessage.classList.remove("text-green-500");
        document.getElementById("reminder-email-send").disabled = false;
        document.getElementById("reminder-email-cancel").disabled = false;
    }

    async function sendReminderEmail() {
        const sendButton = document.getElementById("reminder-email-send");
        const cancelButton = document.getElementById("reminder-email-cancel");
        const modalMessage = document.getElementById("modal-message");
        try {
            // Disable buttons while processing
            sendButton.disabled = true;
            cancelButton.disabled = true;

            const response = await fetch(currentReminder.url, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                }
            });

            if (response.status === 201) {
                const body = await response.json().catch(() => ({}));
                modalMessage.textContent = currentReminder.successMessage(body);
                modalMessage.classList.remove("hidden");
                // the emails are sent: only allow closing the modal
                cancelButton.disabled = false;
                sendButton.disabled = true;
            } else {
                showReminderError("Error sending reminder emails. Please try again.");
            }
        } catch (error) {
            console.error("Error sending reminder emails:", error);
            showReminderError("An error occurred. Please try again.");
        }
    }
</script>
