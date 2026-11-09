@import org.montrealjug.billetterie.entity.Activity
@import org.montrealjug.billetterie.entity.ActivityParticipant
@import org.montrealjug.billetterie.ui.PresentationEvent
@import org.montrealjug.billetterie.ui.PresentationActivity
@import org.montrealjug.billetterie.ui.Utils
@import org.montrealjug.billetterie.entity.Booker
@import java.util.List

@param PresentationEvent event = null
@param Booker booker = null
@param String error = null

<%-- the page of a parent (opened with their personal link): the same look as the home page, with their children --%>
@template.layouts.guest_layout(
title = "Event Activities",
content = @`
<div class="flex flex-col items-center justify-center-safe h-full w-full bg-gray-100 py-2 md:p-2 lg:p-4">
    @if(error != null)
        <div class="bg-red-500 text-white p-4 mb-4 rounded-md w-full max-w-4xl">
            ${error}
        </div>
    @endif

    @if(event != null)
    !{var sortedActivities = event.activities().stream().sorted(java.util.Comparator.comparing(PresentationActivity::time)).toList(); }
    !{var morning = sortedActivities.stream().filter(a -> a.time().isBefore(java.time.LocalTime.NOON)).toList(); }
    !{var afternoon = sortedActivities.stream().filter(a -> !a.time().isBefore(java.time.LocalTime.NOON)).toList(); }
    <div class="w-full max-w-full h-full md:rounded md:h-auto md:max-h-full md:p-4 lg:p-8 lg:max-w-6xl flex flex-col justify-end-safe md:bg-white md:shadow-md">
        <div class="p-2 grow-1 w-full max-w-full md:p-0 overflow-y-auto flex flex-col gap-4">
            <%-- whose page this is, and how it works --%>
            <div class="rounded-lg border-2 border-d4k-orange bg-orange-50 p-3 md:p-4 text-gray-800">
                <p class="font-semibold">👋 ${booker.getFirstName()} ${booker.getLastName()}</p>
                <p class="mt-1 text-sm">
                    Ajoutez chacun de vos enfants à son atelier avec « Ajouter un enfant », puis cliquez sur
                    <b>« Enregistrer les inscriptions »</b> en bas de la page. Revenez ici avec le lien du courriel pour voir ou modifier vos inscriptions.
                </p>
                <p class="mt-1 text-sm text-gray-600">
                    Add each of your children to their workshop with « Add a child », then click
                    <b>« Save registrations »</b> at the bottom of the page. Come back here with the link of the email to see or change your registrations.
                </p>
            </div>

            <%-- event header, as on the home page --%>
            <div class="flex flex-col md:flex-row items-start gap-4 bg-white rounded-lg p-4 shadow-sm md:shadow-none md:p-0">
                <div class="grow-1">
                    <h2 class="text-2xl font-bold text-gray-900">${event.title()}</h2>
                    <p class="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-gray-700">
                        <span>📅 <strong>${Utils.DATE_FORMAT.format(event.date())}</strong></span>
                        @if(event.location() != null && !event.location().isBlank())
                            <span>📍 ${event.location()}</span>
                        @endif
                    </p>
                </div>
            </div>

            @template.layouts.event_description(description = event.description())

            <%-- workshops, morning then afternoon --%>
            @for(var period : List.of("morning", "afternoon"))
                !{var activities = period.equals("morning") ? morning : afternoon; }
                @if(!activities.isEmpty())
                <section class="rounded-lg border-2 ${period.equals("morning") ? "bg-amber-50 border-amber-300" : "bg-indigo-50 border-indigo-300"} p-3 md:p-4">
                    <h3 class="flex flex-wrap items-baseline gap-x-3 text-xl font-bold text-gray-900 mb-3">
                        <span>${period.equals("morning") ? "☀️ Matin / Morning" : "🌇 Après-midi / Afternoon"}</span>
                        <span class="text-sm font-semibold px-2 py-0.5 rounded ${period.equals("morning") ? "bg-amber-100 text-amber-900" : "bg-indigo-100 text-indigo-900"}">
                            ${Utils.TIME_FORMAT.format(activities.getFirst().time())}@if(!activities.getFirst().time().equals(activities.getLast().time())) – ${Utils.TIME_FORMAT.format(activities.getLast().time())}@endif
                        </span>
                    </h3>
                    <div class="grid gap-3 md:grid-cols-2">
                        @for(PresentationActivity activity : activities)
                            !{var waitingCount = activity.totalWaitingQueue(); }
                            !{var seatedCount = activity.totalParticipants() - waitingCount; }
                            <article data-activity-id="${activity.id()}"
                                     data-max-participants="${activity.maxParticipants()}"
                                     data-max-waiting="${activity.maxWaitingQueue()}"
                                     class="bg-white rounded-lg shadow-sm p-3 flex flex-col gap-2">
                                <div class="flex gap-3">
                                    <div class="size-14 shrink-0 md:size-16">
                                        @template.layouts.image_with_fallback(
                                            entityType = "activity",
                                            imageUrl = activity.imageUrl(),
                                            cssClass = "object-cover object-center size-full rounded-lg",
                                            id = activity.id()
                                        )
                                    </div>
                                    <div class="grow-1 min-w-0 flex flex-col">
                                        <div class="flex items-start justify-between gap-2">
                                            <time class="shrink-0 text-lg font-bold text-gray-900">${Utils.TIME_FORMAT.format(activity.time())}</time>
                                            @if(activity.registrationStatus() == Activity.RegistrationStatus.OPEN)
                                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-green-100 text-green-800 text-right">Places / Seats</span>
                                            @elseif(activity.registrationStatus() == Activity.RegistrationStatus.WAITING_LIST)
                                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-orange-100 text-orange-800 text-right">Liste d'attente / Waiting list</span>
                                            @else
                                                <span class="text-xs font-semibold px-2 py-0.5 rounded bg-red-100 text-red-800 text-right">Complet / Full</span>
                                            @endif
                                        </div>
                                        <h4 class="mt-1 font-semibold text-gray-800">@template.layouts.bilingual_text(text = activity.title())</h4>
                                        <details name="activity" class="mt-1">
                                            <summary class="text-sm text-gray-600 underline cursor-pointer">Détails / Details</summary>
                                            <div class="event-description mt-2 text-sm text-gray-700">$unsafe{activity.description()}</div>
                                        </details>
                                    </div>
                                </div>

                                <div class="flex flex-wrap items-center justify-between gap-2 border-t border-gray-100 pt-2">
                                    <p class="text-sm text-gray-700">
                                        <span data-seats>${seatedCount}/${activity.maxParticipants()}</span> places / seats
                                        · <span class="text-orange-700"><span data-waiting>${waitingCount}/${activity.maxWaitingQueue()}</span> en attente / waiting</span>
                                    </p>
                                    @if(activity.registrationStatus().equals(Activity.RegistrationStatus.CLOSED))
                                        <button type="button" disabled data-add-child
                                                class="bg-gray-400 text-white text-sm px-3 py-1.5 rounded cursor-not-allowed">
                                            Complet / Full
                                        </button>
                                    @else
                                        <button type="button" data-add-child
                                                class="bg-d4k-orange text-white text-sm font-semibold px-3 py-1.5 rounded hover:opacity-80 focus:outline-none focus:ring focus:ring-orange-300">
                                            ＋ Ajouter un enfant / Add a child
                                        </button>
                                    @endif
                                </div>

                                <%-- the children of the workshop; yours can be removed --%>
                                <div id="participants-container-${activity.id()}"
                                     class="${activity.participants().isEmpty() && activity.waitingParticipants().isEmpty() ? "hidden" : ""} rounded bg-gray-50 px-3 py-2 text-sm">
                                    <ul id="participants-list-${activity.id()}" class="flex flex-col gap-1">
                                        <li data-seated-section class="${seatedCount == 0 ? "hidden" : ""} font-medium text-gray-700">Inscrits / Registered :</li>
                                        @for(ActivityParticipant activityParticipant : activity.participants())
                                            !{var participant = activityParticipant.getParticipant(); }
                                            <li data-seated class="flex justify-between items-center gap-2">
                                                <span>👧 ${participant.getFirstName()} ${participant.getLastName()} <span class="text-gray-500">(${participant.getYearOfBirth()})</span></span>
                                                @if(booker.getParticipants().contains(participant))
                                                    <button type="button" data-remove-child
                                                            data-first-name="${participant.getFirstName()}"
                                                            data-last-name="${participant.getLastName()}"
                                                            data-year-of-birth="${participant.getYearOfBirth()}"
                                                            class="shrink-0 bg-white border border-red-300 text-red-600 px-2 py-0.5 text-xs rounded hover:bg-red-50 focus:outline-none focus:ring focus:ring-red-300">
                                                        Retirer / Remove
                                                    </button>
                                                @endif
                                            </li>
                                        @endfor
                                        <li data-waiting-section class="${waitingCount == 0 ? "hidden" : ""} pt-1 font-medium text-orange-700">Liste d'attente / Waiting list :</li>
                                        @for(ActivityParticipant activityParticipant : activity.waitingParticipants())
                                            !{var participant = activityParticipant.getParticipant(); }
                                            <li data-waiting-child class="flex justify-between items-center gap-2 text-orange-700">
                                                <span>⏳ ${participant.getFirstName()} ${participant.getLastName()} <span class="text-orange-500">(${participant.getYearOfBirth()})</span></span>
                                                @if(booker.getParticipants().contains(participant))
                                                    <button type="button" data-remove-child
                                                            data-first-name="${participant.getFirstName()}"
                                                            data-last-name="${participant.getLastName()}"
                                                            data-year-of-birth="${participant.getYearOfBirth()}"
                                                            class="shrink-0 bg-white border border-red-300 text-red-600 px-2 py-0.5 text-xs rounded hover:bg-red-50 focus:outline-none focus:ring focus:ring-red-300">
                                                        Retirer / Remove
                                                    </button>
                                                @endif
                                            </li>
                                        @endfor
                                    </ul>
                                </div>
                            </article>
                        @endfor
                    </div>
                </section>
                @endif
            @endfor

            <%-- room for the save bar fixed at the bottom --%>
            <div class="h-20"></div>
        </div>

        <%-- the save bar, fixed at the bottom of the screen --%>
        <div id="submit-changes-container" class="fixed bottom-0 left-0 right-0 w-full bg-white p-3 border-t border-gray-200 flex flex-col items-center gap-1 shadow-md z-40">
            <p id="pending-changes-hint" class="hidden text-sm font-semibold text-orange-700">
                ⚠ Pas encore enregistré / Not saved yet
            </p>
            <button id="submit-changes-button" type="button"
                    class="bg-gray-400 text-white font-semibold px-4 py-2 rounded cursor-not-allowed"
                    disabled>
                Enregistrer les inscriptions / Save registrations
            </button>
        </div>
    </div>
    @else
        <div class="bg-white p-8 rounded shadow-md w-full max-w-4xl">
            Aucun événement pour le moment / There is no event planned currently
        </div>
    @endif
</div>

@if(event != null)
<%-- the popups: built once, filled by the script (the names are text, never html) --%>
<div id="participant-modal" class="fixed inset-0 hidden items-center justify-center bg-black/50 z-50 p-2">
    <div class="bg-white rounded-lg shadow-md p-5 w-full max-w-sm">
        <h2 class="text-lg font-semibold text-gray-800">Ajouter un enfant / Add a child</h2>
        <p class="text-sm text-gray-600 mb-3" data-modal-activity></p>
        <form id="participant-form" class="space-y-3">
            <div>
                <label for="first-name" class="block text-sm text-gray-700">Prénom / First name</label>
                <input type="text" id="first-name" name="firstName" maxlength="100" class="border border-gray-300 rounded px-3 py-2 w-full" required>
            </div>
            <div>
                <label for="last-name" class="block text-sm text-gray-700">Nom / Last name</label>
                <input type="text" id="last-name" name="lastName" maxlength="100" class="border border-gray-300 rounded px-3 py-2 w-full" required>
            </div>
            <div>
                <label for="yearOfBirth" class="block text-sm text-gray-700">Année de naissance / Year of birth</label>
                <input type="number" id="yearOfBirth" name="yearOfBirth" min="2000" class="border border-gray-300 rounded px-3 py-2 w-full" required>
            </div>
            <%-- the parent agrees before booking: the « Add » button stays disabled until it is checked --%>
            <label class="flex items-start gap-2 rounded border border-orange-200 bg-orange-50 p-2 text-sm text-gray-800 cursor-pointer">
                <input type="checkbox" id="responsibility" name="responsibility" required class="mt-0.5 size-4 shrink-0 accent-orange-600 cursor-pointer">
                <span>
                    Je comprends que je réserve une place pour mon enfant et que je suis responsable de sa présence à l'atelier.
                    <span class="block text-gray-600">I understand that I am booking a seat for my child and that I am responsible for their attendance at the workshop.</span>
                </span>
            </label>
            <p id="participant-error" class="text-red-600 text-sm hidden"></p>
            <div class="flex justify-end gap-2">
                <button type="button" data-close-modal class="bg-gray-200 text-gray-700 px-3 py-1.5 rounded hover:bg-gray-300 focus:outline-none focus:ring">Annuler / Cancel</button>
                <button type="submit" id="participant-submit" disabled class="bg-d4k-orange text-white font-semibold px-3 py-1.5 rounded hover:opacity-80 focus:outline-none focus:ring focus:ring-orange-300 disabled:opacity-40 disabled:cursor-not-allowed">Ajouter / Add</button>
            </div>
        </form>
    </div>
</div>
<div id="removal-modal" class="fixed inset-0 hidden items-center justify-center bg-black/50 z-50 p-2">
    <div class="bg-white rounded-lg shadow-md p-5 w-full max-w-sm">
        <h2 class="text-lg font-semibold text-gray-800 mb-2">Retirer / Remove</h2>
        <p class="text-sm text-gray-700">Retirer <b data-removal-name></b> de cet atelier ? / Remove <b data-removal-name></b> from this workshop?</p>
        <p id="removal-error" class="mt-2 text-red-600 text-sm hidden"></p>
        <div class="mt-4 flex justify-end gap-2">
            <button type="button" data-close-modal class="bg-gray-200 text-gray-700 px-3 py-1.5 rounded hover:bg-gray-300 focus:outline-none focus:ring">Annuler / Cancel</button>
            <button type="button" id="removal-confirm" class="bg-red-600 text-white font-semibold px-3 py-1.5 rounded hover:bg-red-700 focus:outline-none focus:ring focus:ring-red-300">Retirer / Remove</button>
        </div>
    </div>
</div>

<script>
    const bookerEmailSignature = "${booker.getEmailSignature()}";
    const eventId = "${event.id()}";
    // the children added on this page, saved together with « Save registrations »
    const pendingParticipants = [];
    let currentActivityId = null;
    let pendingRemoval = null;

    const article = activityId => document.querySelector("article[data-activity-id='" + activityId + "']");
    const counter = (element) => element.textContent.split("/").map(Number);

    function openModal(modal) {
        modal.classList.remove("hidden");
        modal.classList.add("flex");
    }
    function closeModal(modal) {
        modal.classList.add("hidden");
        modal.classList.remove("flex");
    }
    document.querySelectorAll("[data-close-modal]").forEach(button =>
        button.addEventListener("click", () => closeModal(button.closest(".fixed")))
    );

    // --- add a child (pending until saved) ---------------------------------------------------------
    const participantModal = document.getElementById("participant-modal");
    const participantForm = document.getElementById("participant-form");
    const participantError = document.getElementById("participant-error");
    participantForm.yearOfBirth.max = new Date().getFullYear();
    // « Add » only once the parent checked that they are responsible for the attendance of their child
    const responsibility = document.getElementById("responsibility");
    const participantSubmit = document.getElementById("participant-submit");
    const updateParticipantSubmit = () => { participantSubmit.disabled = !responsibility.checked; };
    responsibility.addEventListener("change", updateParticipantSubmit);

    document.querySelectorAll("[data-add-child]:not([disabled])").forEach(button =>
        button.addEventListener("click", () => {
            const card = button.closest("article");
            currentActivityId = Number(card.dataset.activityId);
            participantForm.reset();
            updateParticipantSubmit();
            participantError.classList.add("hidden");
            participantModal.querySelector("[data-modal-activity]").textContent = card.querySelector("h4").innerText.trim();
            openModal(participantModal);
            participantForm.firstName.focus();
        })
    );

    participantForm.addEventListener("submit", event => {
        event.preventDefault();
        const firstName = participantForm.firstName.value.trim();
        const lastName = participantForm.lastName.value.trim();
        const yearOfBirth = parseInt(participantForm.yearOfBirth.value);
        if (!responsibility.checked) {
            return;
        }
        if (!firstName || !lastName || !yearOfBirth) {
            showError(participantError, "Merci de remplir tous les champs. / Please fill in all fields.");
            return;
        }
        const alreadyPending = pendingParticipants.some(p =>
            p.activityId === currentActivityId &&
            p.firstName.toLowerCase() === firstName.toLowerCase() &&
            p.lastName.toLowerCase() === lastName.toLowerCase() &&
            p.yearOfBirth === yearOfBirth
        );
        if (alreadyPending) {
            showError(participantError, "Cet enfant est déjà ajouté à cet atelier. / This child is already added to this workshop.");
            return;
        }
        const participant = { activityId: currentActivityId, firstName, lastName, yearOfBirth, bookerEmailSignature };
        pendingParticipants.push(participant);
        addPendingChild(participant);
        updateSaveBar();
        closeModal(participantModal);
    });

    function addPendingChild(participant) {
        const card = article(participant.activityId);
        const list = document.getElementById("participants-list-" + participant.activityId);
        const [seated, maxSeats] = counter(card.querySelector("[data-seats]"));
        const waiting = seated >= maxSeats;

        const item = document.createElement("li");
        item.className = "flex justify-between items-center gap-2 " + (waiting ? "text-orange-700" : "");
        const name = document.createElement("span");
        name.textContent = (waiting ? "⏳ " : "👧 ") + participant.firstName + " " + participant.lastName + " (" + participant.yearOfBirth + ")";
        const badge = document.createElement("span");
        badge.className = "ml-1 text-xs font-semibold px-1.5 rounded bg-orange-100 text-orange-800";
        badge.textContent = "à enregistrer / to save";
        name.appendChild(badge);
        const remove = document.createElement("button");
        remove.type = "button";
        remove.className = "shrink-0 bg-white border border-gray-300 text-gray-700 px-2 py-0.5 text-xs rounded hover:bg-gray-50";
        remove.textContent = "Annuler / Undo";
        remove.addEventListener("click", () => {
            pendingParticipants.splice(pendingParticipants.indexOf(participant), 1);
            item.remove();
            changeCount(card, waiting, -1);
            updateSaveBar();
        });
        item.append(name, remove);

        const header = list.querySelector(waiting ? "[data-waiting-section]" : "[data-seated-section]");
        header.classList.remove("hidden");
        // after the last child of the section
        if (waiting) {
            list.appendChild(item);
        } else {
            list.insertBefore(item, list.querySelector("[data-waiting-section]"));
        }
        document.getElementById("participants-container-" + participant.activityId).classList.remove("hidden");
        changeCount(card, waiting, 1);
    }

    function changeCount(card, waiting, delta) {
        const element = card.querySelector(waiting ? "[data-waiting]" : "[data-seats]");
        const [count, max] = counter(element);
        element.textContent = (count + delta) + "/" + max;
        // the waiting list is full: no more child for this workshop
        if (waiting) {
            const button = card.querySelector("[data-add-child]");
            const full = count + delta >= max;
            button.disabled = full;
            button.classList.toggle("bg-gray-400", full);
            button.classList.toggle("cursor-not-allowed", full);
            button.classList.toggle("bg-d4k-orange", !full);
        }
    }

    // --- save the added children ---------------------------------------------------------------------
    const saveButton = document.getElementById("submit-changes-button");
    const pendingHint = document.getElementById("pending-changes-hint");
    function updateSaveBar() {
        const pending = pendingParticipants.length > 0;
        saveButton.disabled = !pending;
        saveButton.classList.toggle("bg-gray-400", !pending);
        saveButton.classList.toggle("cursor-not-allowed", !pending);
        saveButton.classList.toggle("bg-d4k-orange", pending);
        saveButton.classList.toggle("hover:opacity-80", pending);
        pendingHint.classList.toggle("hidden", !pending);
    }

    let submitting = false;
    saveButton.addEventListener("click", async () => {
        if (submitting || pendingParticipants.length === 0) return;
        // no double submission while the request is in flight
        submitting = true;
        saveButton.disabled = true;
        try {
            const response = await fetch("/events/" + eventId + "/registerParticipants", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(pendingParticipants),
            });
            if (response.ok) {
                pendingParticipants.length = 0;
                alert("Inscriptions enregistrées ! Un courriel de confirmation est en route.\nRegistrations saved! A confirmation email is on its way.");
                // the children as the server registered them (seat or waiting list)
                window.location.reload();
            } else {
                const errorData = await response.json().catch(() => ({}));
                alert(errorData.message || "L'enregistrement a échoué. / Saving failed.");
            }
        } catch (error) {
            console.error("Error during registration:", error);
            alert("Une erreur est survenue, merci de réessayer. / An error occurred, please try again.");
        } finally {
            submitting = false;
            updateSaveBar();
        }
    });

    // leaving with children not saved: the browser asks first
    window.addEventListener("beforeunload", event => {
        if (pendingParticipants.length > 0 && !submitting) {
            event.preventDefault();
        }
    });

    // --- remove one of your children (saved at once) --------------------------------------------------
    const removalModal = document.getElementById("removal-modal");
    const removalError = document.getElementById("removal-error");
    document.querySelectorAll("[data-remove-child]").forEach(button =>
        button.addEventListener("click", () => {
            pendingRemoval = {
                activityId: Number(button.closest("article").dataset.activityId),
                firstName: button.dataset.firstName,
                lastName: button.dataset.lastName,
                yearOfBirth: Number(button.dataset.yearOfBirth),
                bookerEmailSignature: bookerEmailSignature,
            };
            removalModal.querySelectorAll("[data-removal-name]").forEach(element =>
                element.textContent = pendingRemoval.firstName + " " + pendingRemoval.lastName
            );
            removalError.classList.add("hidden");
            openModal(removalModal);
        })
    );
    document.getElementById("removal-confirm").addEventListener("click", async () => {
        try {
            const response = await fetch("/events/" + eventId + "/removeParticipant", {
                method: "DELETE",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(pendingRemoval),
            });
            if (response.ok) {
                window.location.reload();
            } else {
                const errorData = await response.json().catch(() => ({}));
                showError(removalError, errorData.message || "Le retrait a échoué. / Removal failed.");
            }
        } catch (error) {
            console.error("Error during removal:", error);
            showError(removalError, "Une erreur est survenue, merci de réessayer. / An error occurred, please try again.");
        }
    });

    function showError(element, message) {
        element.textContent = message;
        element.classList.remove("hidden");
    }
</script>
@endif
`)
