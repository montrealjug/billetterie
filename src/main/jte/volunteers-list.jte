@import java.util.List
@import org.montrealjug.billetterie.email.EmailTexts
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.MealOption
@import org.montrealjug.billetterie.entity.WorkshopType
@import org.montrealjug.billetterie.ui.VolunteersController.VolunteerRow

@param List<VolunteerRow> rows
@param Event activeEvent = null
@param List<MealOption> mealOptions
@param String baseUrl
@param String importMessage = null
@param EmailTexts allTexts
@param EmailTexts checkedInTexts
@param java.util.Map<Long, org.montrealjug.billetterie.service.ExpenseService.ToHandle> receiptsToHandle = java.util.Map.of()
@param boolean pendingReceiptsOnly = false

!{var attendingCount = rows.stream().filter(r -> Boolean.TRUE.equals(r.attending())).count(); }
!{var notAttendingCount = rows.stream().filter(r -> Boolean.FALSE.equals(r.attending())).count(); }
!{var checkedInCount = rows.stream().filter(VolunteerRow::isCheckedIn).count(); }
<%-- the volunteers without email can't be emailed --%>
!{var allRecipients = rows.stream().filter(r -> r.volunteer().hasEmail()).count(); }
!{var checkedInRecipients = rows.stream().filter(r -> r.isCheckedIn() && r.volunteer().hasEmail()).count(); }

@template.layouts.admin_layout(title = "Volunteers", content = @`

<%-- same structure as the booker list: on desktop only the list scrolls, on mobile the whole page --%>
<div class="md:flex-1 md:min-h-0 flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl md:flex-1 md:min-h-0 flex flex-col">
        <div class="shrink-0 mb-3">
            @if(importMessage != null)
                <p class="mb-2 bg-blue-50 border border-blue-200 text-blue-900 px-3 py-2 rounded text-sm">${importMessage}</p>
            @endif
            <div class="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
                <div class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
                    <p class="font-semibold">${rows.size()} volunteers</p>
                    @if(activeEvent != null)
                        <p class="text-gray-600">${activeEvent.getTitle()}:
                            <span class="text-green-700">${attendingCount} attending</span> ·
                            <span class="text-red-700">${notAttendingCount} not attending</span> ·
                            <span class="text-gray-500">${rows.size() - attendingCount - notAttendingCount} no answer</span> ·
                            <span class="text-green-700 font-medium">${checkedInCount} checked in</span>
                        </p>
                    @else
                        <p class="text-gray-500">No active event: check-in is disabled.</p>
                    @endif
                </div>
                <div class="flex flex-wrap gap-2 text-sm">
                    <a href="/admin/volunteers/add"
                       class="bg-green-500 text-white font-medium px-3 py-1.5 rounded hover:bg-green-600 focus:outline-none focus:ring focus:ring-green-300">
                        Add volunteer
                    </a>
                    <button type="button" onclick="openCsvImport()"
                            class="bg-green-600 text-white font-medium px-3 py-1.5 rounded hover:bg-green-700 focus:outline-none focus:ring focus:ring-green-300">
                        Add from CSV
                    </button>
                    <%-- in the order of the workflow, as on the active event of the Events page (③ Feedback: on the event) --%>
                    <button type="button" onclick="openVolunteerEmail('ALL')"
                            title="① When the event is set: every volunteer, with their personal page (morning / afternoon, workshop, meal)"
                            class="bg-red-500 text-white font-medium px-3 py-1.5 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                        ① Contact all volunteers
                    </button>
                    <button type="button" onclick="openVolunteerEmail('CHECKED_IN')"
                            title="② On the day: the volunteers checked in"
                            class="bg-red-500 text-white font-medium px-3 py-1.5 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                        ② Contact checked-in volunteers
                    </button>
                </div>
            </div>
            <div class="w-full mt-3 flex items-center gap-3">
                <input type="search" id="volunteer-search"
                       placeholder="Search a volunteer (name, email)…"
                       aria-label="Search volunteers"
                       class="flex-1 bg-white border border-gray-300 rounded px-3 py-1.5 text-sm focus:outline-none focus:ring focus:ring-blue-300">
                <p class="shrink-0 text-xs text-gray-500 hidden" id="volunteer-search-count"></p>
            </div>
            <%-- the expenses to handle: the volunteers with receipts to review, or approved and not reimbursed yet --%>
            !{var toReview = receiptsToHandle.values().stream().mapToLong(org.montrealjug.billetterie.service.ExpenseService.ToHandle::toReview).sum(); }
            !{var toReimburse = receiptsToHandle.values().stream().mapToLong(org.montrealjug.billetterie.service.ExpenseService.ToHandle::toReimburse).sum(); }
            <label class="mt-2 inline-flex items-center gap-2 text-sm cursor-pointer select-none">
                <input type="checkbox" id="pending-receipts-only" class="h-4 w-4 accent-orange-600 cursor-pointer"
                       checked="${pendingReceiptsOnly}">
                <span>🧾 Receipts to review or reimburse only
                    <span class="text-gray-500">(${toReview} to review, ${toReimburse} to reimburse, ${receiptsToHandle.size()} volunteer(s))</span></span>
            </label>
        </div>

        <div class="md:flex-1 md:min-h-0 md:overflow-y-auto md:pr-2 border-t border-gray-200">
            <div class="hidden md:grid grid-cols-[16rem_minmax(0,1fr)_auto] gap-4 px-2 py-1 text-xs font-semibold text-gray-500 uppercase sticky top-0 bg-white border-b border-gray-200 z-10">
                <span>Volunteer</span><span>${activeEvent != null ? activeEvent.getTitle() : "Active event"}</span><span></span>
            </div>
            @if(rows.isEmpty())
                <p class="text-sm text-gray-500 px-2 py-3">${pendingReceiptsOnly ? "No receipt to review or reimburse." : "No volunteer yet: add the first one."}</p>
            @endif
            <p class="text-sm text-gray-500 hidden px-2 py-2" id="volunteer-search-empty">No volunteer matches this search.</p>
            @for(var loopRow : gg.jte.support.ForSupport.of(rows))
                !{var row = loopRow.get(); }
                !{var volunteer = row.volunteer(); }
                <%-- with an active event: the ones who accepted, then no answer, then not coming; a title for each part --%>
                @if(activeEvent != null && (loopRow.isFirst() || rows.get(loopRow.getIndex() - 1).part() != row.part()))
                    @if(row.part() == 0)
                        <p class="px-2 pt-2 pb-1 text-xs font-semibold uppercase tracking-wide text-green-700" data-volunteer-part>✓ Coming to ${activeEvent.getTitle()}</p>
                    @elseif(row.part() == 1)
                        <p class="px-2 pt-3 pb-1 text-xs font-semibold uppercase tracking-wide text-gray-500" data-volunteer-part>? No answer yet</p>
                    @else
                        <p class="px-2 pt-3 pb-1 text-xs font-semibold uppercase tracking-wide text-red-700" data-volunteer-part>✗ Not coming</p>
                    @endif
                @endif
                <div class="grid grid-cols-1 md:grid-cols-[16rem_minmax(0,1fr)_auto] gap-x-4 gap-y-1 items-start px-2 py-1.5 border-b border-gray-200 hover:bg-gray-50"
                     data-volunteer="${volunteer.getFirstName()} ${volunteer.getLastName()} ${volunteer.getEmail()}">
                    <div class="min-w-0">
                        <p class="text-sm font-medium truncate">${volunteer.getFirstName()} ${volunteer.getLastName()}</p>
                        <p class="text-xs text-gray-500 truncate" title="${volunteer.getEmail()}">${volunteer.getEmail()}</p>
                        <p class="mt-0.5 flex flex-wrap gap-1 text-xs">
                            <span class="px-1.5 rounded ${row.checkedInEvents() > 0 ? "bg-green-100 text-green-800" : "bg-gray-100 text-gray-500"}"
                                  title="Number of events this volunteer was checked in to">${row.checkedInEvents()} event(s)</span>
                            @if(!volunteer.hasEmail())
                                <span class="px-1.5 rounded bg-yellow-100 text-yellow-800" title="No email: no message, no personal link">no email</span>
                            @endif
                            @if(volunteer.canSignIn())
                                <span class="px-1.5 rounded bg-gray-100 text-gray-600" title="Can sign in to the volunteer space">🔑 ${volunteer.getUsername()}</span>
                            @endif
                            @if(receiptsToHandle.containsKey(volunteer.getId()))
                                !{var handle = receiptsToHandle.get(volunteer.getId()); }
                                <button type="button" data-receipts="${volunteer.getId()}"
                                        data-volunteer-name="${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                        class="px-1.5 rounded bg-orange-100 text-orange-800 border border-orange-300 hover:bg-orange-200 font-medium"
                                        title="The receipts of this volunteer">🧾 @if(handle.toReview() > 0)${handle.toReview()} to review@endif@if(handle.toReview() > 0 && handle.toReimburse() > 0) · @endif@if(handle.toReimburse() > 0)${handle.toReimburse()} to reimburse@endif</button>
                            @endif
                            @template.layouts.diet_badges(volunteer = volunteer)
                        </p>
                        <%-- the default workshop, for every event; the workshop of one event is changed on its Workshops page --%>
                        <select data-volunteer-default-workshop="${volunteer.getId()}" aria-label="Default workshop of ${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                title="Default workshop: where the volunteer helps at every event, unless moved on the Workshops page of an event"
                                class="mt-1 max-w-full text-xs border rounded px-1 py-0.5 ${volunteer.getDefaultWorkshopType() == null ? "border-gray-300 text-gray-500" : "border-teal-200 bg-teal-50 text-teal-800"}">
                            <option value="" selected="${volunteer.getDefaultWorkshopType() == null}">👥 no default workshop</option>
                            @for(WorkshopType type : WorkshopType.values())
                                <option value="${type.name()}" selected="${type == volunteer.getDefaultWorkshopType()}">👥 ${type.label()}</option>
                            @endfor
                        </select>
                        <%-- the role: what the volunteer can do (see VolunteerRole) --%>
                        <label class="mt-1 flex items-center gap-1 text-xs w-fit" title="What the volunteer can do: each role has the rights of the ones below">
                            <span class="text-gray-500">🛡</span>
                            <select data-volunteer-role="${volunteer.getId()}" aria-label="Role of ${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                    class="border rounded px-1 py-0.5 ${volunteer.getRole() == org.montrealjug.billetterie.entity.VolunteerRole.VOLUNTEER ? "border-gray-300 text-gray-600" : "border-purple-300 bg-purple-50 text-purple-800 font-medium"}">
                                @for(var role : org.montrealjug.billetterie.entity.VolunteerRole.values())
                                    <option value="${role.name()}" selected="${role == volunteer.getRole()}">${role.label()}</option>
                                @endfor
                            </select>
                            @if(volunteer.getRole() != org.montrealjug.billetterie.entity.VolunteerRole.VOLUNTEER && !volunteer.canSignIn())
                                <span class="text-yellow-700">(no account yet)</span>
                            @endif
                        </label>
                    </div>

                    <div class="flex flex-wrap items-center gap-2 text-xs">
                        @if(activeEvent != null)
                            @if(Boolean.TRUE.equals(row.attending()))
                                <span class="px-2 rounded bg-green-100 text-green-800" title="The periods the volunteer comes for">attending@if(row.participation() != null && !Boolean.FALSE.equals(row.participation().getMorning())) ☀️@endif@if(row.participation() != null && !Boolean.FALSE.equals(row.participation().getAfternoon())) 🌇@endif</span>
                            @elseif(Boolean.FALSE.equals(row.attending()))
                                <span class="px-2 rounded bg-red-100 text-red-800">not attending</span>
                            @else
                                <span class="px-2 rounded bg-gray-100 text-gray-500">no answer</span>
                            @endif
                            <%-- an admin can choose or change the meal on behalf of the volunteer --%>
                            !{var currentMeal = row.participation() == null ? null : row.participation().getMealOption(); }
                            @if(!mealOptions.isEmpty())
                                <select data-volunteer-meal="${volunteer.getId()}" aria-label="Meal of ${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                        class="max-w-48 border rounded px-1 py-0.5 ${currentMeal == null && Boolean.TRUE.equals(row.attending()) ? "border-yellow-400 bg-yellow-50 text-yellow-800" : "border-gray-300"}">
                                    <option value="" selected="${currentMeal == null}">🍽 no meal chosen</option>
                                    @for(MealOption option : mealOptions)
                                        <option value="${option.getId()}" selected="${currentMeal != null && currentMeal.getId().equals(option.getId())}">🍽 ${option.getLabel()}</option>
                                    @endfor
                                </select>
                            @else
                                <span class="text-gray-400" title="Add meal options from the Events page (Meals button)">no meal options</span>
                            @endif
                            <label class="flex items-center gap-1 cursor-pointer select-none">
                                <input type="checkbox" class="h-4 w-4 accent-green-600 cursor-pointer"
                                       data-volunteer-checkin="${volunteer.getId()}"
                                       checked="${row.isCheckedIn()}"
                                       aria-label="Check in ${volunteer.getFirstName()} ${volunteer.getLastName()}">
                                <span>checked in</span>
                            </label>
                        @else
                            <span class="text-gray-400">—</span>
                        @endif
                    </div>

                    <div class="flex flex-wrap gap-1.5 md:justify-end text-xs">
                        @if(!volunteer.canSignIn() && volunteer.hasEmail())
                            <%-- the same button while an invitation is waiting: sending again replaces it --%>
                            <button type="button" data-invite-volunteer="${volunteer.getId()}"
                                    data-volunteer-name="${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                    data-volunteer-email="${volunteer.getEmail()}"
                                    class="bg-orange-500 text-white px-2.5 py-1 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-300"
                                    title="Email a link to create their account (a new invitation replaces the previous one)">
                                ✉ Invite
                            </button>
                        @endif
                        @if(volunteer.getEmailSignature() != null)
                            <button type="button"
                                    class="bg-gray-200 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-300 focus:outline-none focus:ring"
                                    data-copy-link="${baseUrl}/volunteers/${volunteer.getEmailSignature()}"
                                    title="Copy the personal link of this volunteer">
                                Copy link
                            </button>
                        @endif
                        <a href="/admin/volunteers/${volunteer.getId()}"
                           class="bg-blue-500 text-white px-2.5 py-1 rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                            Edit
                        </a>
                        <button type="button" data-delete-volunteer="${volunteer.getId()}"
                                data-volunteer-name="${volunteer.getFirstName()} ${volunteer.getLastName()}"
                                class="bg-red-500 text-white px-2.5 py-1 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                            Delete
                        </button>
                    </div>
                </div>
            @endfor
        </div>
    </div>
</div>

<%-- CSV import: a file, or names pasted from a spreadsheet --%>
<div id="csv-import-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
    <form method="POST" action="/admin/volunteers/import" enctype="multipart/form-data"
          class="bg-white rounded-lg shadow-md p-4 md:p-6 w-full max-w-lg max-h-full overflow-y-auto space-y-3">
        <h2 class="text-lg font-semibold text-gray-800">Add volunteers from a CSV</h2>
        <p class="text-sm text-gray-600">One volunteer per line: the full name, optionally followed by the email (; or , separated). Already known volunteers are skipped.</p>
        <div>
            <label for="csv-file" class="block text-sm font-medium text-gray-700">CSV file</label>
            <input type="file" id="csv-file" name="file" accept=".csv,.txt,text/csv,text/plain" class="w-full text-sm">
        </div>
        <div>
            <label for="csv-text" class="block text-sm font-medium text-gray-700">… or paste the names</label>
            <textarea id="csv-text" name="text" rows="5" placeholder="Tremblay Julie&#10;Roy Camille;camille@example.com"
                      class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300"></textarea>
        </div>
        <fieldset class="text-sm">
            <legend class="font-medium text-gray-700">Order of the names</legend>
            <label class="mr-4"><input type="radio" name="nameOrder" value="LAST_NAME_FIRST" checked> Nom Prénom</label>
            <label><input type="radio" name="nameOrder" value="FIRST_NAME_FIRST"> Prénom Nom</label>
        </fieldset>
        <div class="flex justify-end gap-2">
            <button type="button" onclick="closeCsvImport()"
                    class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Cancel</button>
            <button type="submit" class="bg-green-600 text-white px-3 py-1 rounded hover:bg-green-700 focus:outline-none focus:ring focus:ring-green-300">Import</button>
        </div>
    </form>
</div>

<%-- default messages of the "contact" buttons (editable in the popup before sending) --%>
<%-- the receipts of a volunteer: look at each one, approve it, or reject it with an (editable) email --%>
<div id="receipts-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded shadow-lg w-full max-w-3xl max-h-[92vh] flex flex-col">
        <div class="flex items-center justify-between gap-2 px-4 py-3 border-b border-gray-200">
            <h2 class="text-lg font-semibold text-gray-800" id="receipts-title">Receipts</h2>
            <button type="button" onclick="closeReceipts()" class="text-sm bg-gray-200 px-3 py-1 rounded hover:bg-gray-300">Close</button>
        </div>
        <div class="overflow-y-auto p-4 space-y-4" id="receipts-list"></div>
    </div>
</div>

<div id="reimburse-modal" class="fixed inset-0 z-[60] hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded shadow-lg w-full max-w-md p-4 space-y-3">
        <h2 class="text-lg font-semibold text-gray-800">Reimbursed</h2>
        <p class="text-sm text-gray-600" id="reimburse-summary"></p>
        <div>
            <label for="reimburse-by" class="block text-sm text-gray-700 mb-1">Reimbursed by (first name of the organizer)</label>
            <input type="text" id="reimburse-by" maxlength="100" autocomplete="off"
                   class="w-full border border-gray-300 rounded px-3 py-2 text-sm focus:outline-none focus:ring focus:ring-blue-300">
        </div>
        <p class="text-sm hidden" id="reimburse-message"></p>
        <div class="flex justify-end gap-2">
            <button type="button" onclick="closeReimburse()" class="bg-gray-200 text-gray-800 px-3 py-1.5 rounded hover:bg-gray-300">Cancel</button>
            <button type="button" id="reimburse-send" onclick="sendReimburse()"
                    class="bg-blue-600 text-white px-3 py-1.5 rounded hover:bg-blue-700">Save</button>
        </div>
    </div>
</div>

<div id="reject-modal" class="fixed inset-0 z-[60] hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded shadow-lg w-full max-w-2xl max-h-[92vh] overflow-y-auto p-4 space-y-3">
        <h2 class="text-lg font-semibold text-gray-800">Reject the receipt</h2>
        <p class="text-sm text-gray-600" id="reject-summary"></p>
        <div>
            <label for="reject-reason" class="block text-sm text-gray-700 mb-1">Reason (shown to the volunteer)</label>
            <textarea id="reject-reason" rows="2" maxlength="1000"
                      class="w-full border border-gray-300 rounded px-3 py-2 text-sm focus:outline-none focus:ring focus:ring-blue-300"
                      placeholder="la photo ne montre que la ligne du relevé bancaire / the photo only shows the bank statement line"></textarea>
        </div>
        <div id="reject-email-fields" class="space-y-2">
            <label for="reject-subject" class="block text-sm text-gray-700">Email to the volunteer</label>
            <input type="text" id="reject-subject"
                   class="w-full border border-gray-300 rounded px-3 py-2 text-sm focus:outline-none focus:ring focus:ring-blue-300">
            <textarea id="reject-body" rows="10"
                      class="w-full border border-gray-300 rounded px-3 py-2 text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300"></textarea>
            <p class="text-xs text-gray-500">The reason replaces <code>{reason}</code>; a link to the volunteer's expenses is added below the message.</p>
        </div>
        <p class="text-sm hidden" id="reject-message"></p>
        <div class="flex flex-wrap justify-end gap-2">
            <button type="button" onclick="closeReject()" class="bg-gray-200 text-gray-800 px-3 py-1.5 rounded hover:bg-gray-300">Cancel</button>
            <button type="button" id="reject-silently" onclick="sendReject(false)"
                    class="bg-gray-600 text-white px-3 py-1.5 rounded hover:bg-gray-700">Reject without email</button>
            <button type="button" id="reject-send" onclick="sendReject(true)"
                    class="bg-red-500 text-white px-3 py-1.5 rounded hover:bg-red-600">Reject and send the email</button>
        </div>
    </div>
</div>

<textarea hidden id="email-default-ALL-subject">${allTexts.subject()}</textarea>
<textarea hidden id="email-default-ALL-body">${allTexts.body()}</textarea>
<textarea hidden id="email-default-CHECKED_IN-subject">${checkedInTexts.subject()}</textarea>
<textarea hidden id="email-default-CHECKED_IN-body">${checkedInTexts.body()}</textarea>

<%-- email popup --%>
<div id="volunteer-email-modal" class="fixed inset-0 z-50 hidden items-center justify-center bg-black/50 p-2">
    <div class="bg-white rounded-lg shadow-md p-4 md:p-6 w-full max-w-2xl max-h-full overflow-y-auto">
        <h2 class="text-lg font-semibold text-gray-800" id="volunteer-email-title"></h2>
        <p class="text-sm text-gray-600 mb-3" id="volunteer-email-recipients"></p>
        <label class="block text-sm font-medium text-gray-700" for="volunteer-email-subject">Subject</label>
        <input type="text" id="volunteer-email-subject"
               class="w-full mb-3 px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
        <label class="block text-sm font-medium text-gray-700" for="volunteer-email-body">Message</label>
        <textarea id="volunteer-email-body" rows="12"
                  class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300"></textarea>
        <p class="text-xs text-gray-500 mt-1">
            Ready to send: {firstName} and {link} (the personal page of each volunteer) are replaced for each volunteer;
            [Text]({link}) is a button. Default texts: Emails page.
        </p>
        <label class="flex items-center gap-2 text-sm mt-2 cursor-pointer select-none" id="volunteer-email-throttled-row">
            <input type="checkbox" id="volunteer-email-throttled" class="h-4 w-4 cursor-pointer">
            <span>Send gradually (50 emails per minute at most), to stay under the limits of the email provider</span>
        </label>
        <p class="text-sm mt-2 hidden" id="volunteer-email-message"></p>
        <div class="flex justify-end gap-2 mt-4">
            <button type="button" id="volunteer-email-cancel" onclick="closeVolunteerEmail()"
                    class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">Cancel</button>
            <button type="button" id="volunteer-email-send" onclick="sendVolunteerEmail()"
                    class="bg-red-500 text-white px-3 py-1 rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">Send</button>
        </div>
    </div>
</div>

<script>
    // --- the receipts to review
    const receiptsModal = document.getElementById("receipts-modal");
    const rejectModal = document.getElementById("reject-modal");
    let receiptsVolunteer = null;
    let rejecting = null;
    let reviewed = false;

    document.getElementById("pending-receipts-only").addEventListener("change", event => {
        window.location.search = event.target.checked ? "?pendingReceiptsOnly=true" : "";
    });

    document.querySelectorAll("[data-receipts]").forEach(button =>
        button.addEventListener("click", () => openReceipts(button.dataset.receipts, button.dataset.volunteerName))
    );

    async function openReceipts(volunteerId, name) {
        receiptsVolunteer = volunteerId;
        document.getElementById("receipts-title").textContent = "Receipts of " + name;
        const list = document.getElementById("receipts-list");
        list.replaceChildren(text("p", "Loading…", "text-sm text-gray-500"));
        receiptsModal.classList.replace("hidden", "flex");
        const response = await fetch("/admin/volunteers/" + volunteerId + "/expenses");
        if (!response.ok) {
            list.replaceChildren(text("p", "The receipts could not be loaded.", "text-sm text-red-600"));
            return;
        }
        const receipts = await response.json();
        list.replaceChildren(...receipts.map(renderReceipt));
    }

    function closeReceipts() {
        receiptsModal.classList.replace("flex", "hidden");
        if (reviewed) window.location.reload();
    }

    function text(tag, content, className) {
        const element = document.createElement(tag);
        element.textContent = content;
        if (className) element.className = className;
        return element;
    }

    const STATUS = {
        PENDING: ["⏳ To review", "bg-yellow-100 text-yellow-800"],
        APPROVED: ["✓ Approved, to reimburse", "bg-green-100 text-green-800"],
        REIMBURSED: ["💸 Reimbursed", "bg-blue-100 text-blue-800"],
        REJECTED: ["✗ Rejected", "bg-red-100 text-red-700"],
    };

    // the texts of the receipt are inserted as text, never as html
    function renderReceipt(receipt) {
        const item = document.createElement("article");
        const status = receipt.reimbursedBy ? "REIMBURSED" : receipt.status;
        item.className = "border rounded p-3 space-y-1 text-sm " + (status === "PENDING" || status === "APPROVED" ? "border-orange-300" : "border-gray-200");
        const details = document.createElement("div");
        details.className = "min-w-0 space-y-1 text-sm";
        const header = document.createElement("p");
        header.className = "flex flex-wrap items-center gap-2";
        header.append(text("span", receipt.amount, "font-semibold text-base"), text("span", STATUS[status][0], "text-xs px-2 py-0.5 rounded " + STATUS[status][1]));
        details.append(
            header,
            text("p", receipt.description),
            text("p", "Receipt of " + receipt.purchaseDate + (receipt.event ? " · " + receipt.event : "") + " · sent on " + receipt.submitted, "text-xs text-gray-500")
        );
        if (receipt.reason) details.append(text("p", "Reason: " + receipt.reason, "text-xs text-red-700"));
        if (receipt.reviewer) details.append(text("p", "Reviewed by " + receipt.reviewer, "text-xs text-gray-500"));
        if (receipt.reimbursedBy) details.append(text("p", "💸 Reimbursed by " + receipt.reimbursedBy + " on " + receipt.reimbursedOn, "text-xs text-blue-800"));
        // the site never keeps the receipt: it is in the team's mailbox
        details.append(text("p", "📧 Receipt (" + receipt.fileType + ") emailed to " + receipt.emailedTo + " when sent", "text-xs text-gray-500 break-words"));
        const actions = document.createElement("div");
        actions.className = "flex flex-wrap gap-2 pt-1";
        if (receipt.reimbursedBy) {
            // reimbursed: nothing left to do
        } else if (receipt.status === "APPROVED") {
            const reimburse = text("button", "💸 Reimbursed…", "text-xs bg-blue-600 text-white px-2.5 py-1 rounded hover:bg-blue-700");
            reimburse.type = "button";
            reimburse.addEventListener("click", () => openReimburse(receipt, item));
            actions.append(reimburse);
        }
        if (receipt.status !== "APPROVED" && !receipt.reimbursedBy) {
            const approve = text("button", "✓ Approve", "text-xs bg-green-600 text-white px-2.5 py-1 rounded hover:bg-green-700");
            approve.type = "button";
            approve.addEventListener("click", async () => {
                approve.disabled = true;
                const response = await fetch("/admin/expenses/" + receipt.id + "/approve", { method: "POST" });
                if (response.ok) {
                    reviewed = true;
                    item.replaceWith(renderReceipt({ ...receipt, ...(await response.json()) }));
                } else {
                    approve.disabled = false;
                }
            });
            actions.append(approve);
        }
        if (receipt.status !== "REJECTED" && !receipt.reimbursedBy) {
            const reject = text("button", "✗ Reject", "text-xs bg-red-500 text-white px-2.5 py-1 rounded hover:bg-red-600");
            reject.type = "button";
            reject.addEventListener("click", () => openReject(receipt, item));
            actions.append(reject);
        }
        details.append(actions);
        item.append(details);
        return item;
    }

    // an approved receipt paid back: the first name of the organizer who did it
    const reimburseModal = document.getElementById("reimburse-modal");
    let reimbursing = null;
    function openReimburse(receipt, item) {
        reimbursing = { receipt, item };
        document.getElementById("reimburse-summary").textContent = receipt.volunteer + " · " + receipt.amount + " · " + receipt.description;
        document.getElementById("reimburse-by").value = "";
        document.getElementById("reimburse-message").classList.add("hidden");
        reimburseModal.classList.replace("hidden", "flex");
        document.getElementById("reimburse-by").focus();
    }
    function closeReimburse() {
        reimburseModal.classList.replace("flex", "hidden");
        reimbursing = null;
    }
    async function sendReimburse() {
        const message = document.getElementById("reimburse-message");
        const reimbursedBy = document.getElementById("reimburse-by").value.trim();
        if (!reimbursedBy) {
            message.textContent = "Who reimbursed it? Their first name.";
            message.className = "text-sm text-red-600";
            return;
        }
        const button = document.getElementById("reimburse-send");
        button.disabled = true;
        const response = await fetch("/admin/expenses/" + reimbursing.receipt.id + "/reimburse", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ reimbursedBy }),
        });
        button.disabled = false;
        const result = await response.json().catch(() => ({}));
        if (!response.ok) {
            message.textContent = result.message || "The reimbursement could not be saved.";
            message.className = "text-sm text-red-600";
            return;
        }
        reviewed = true;
        reimbursing.item.replaceWith(renderReceipt({ ...reimbursing.receipt, ...result }));
        closeReimburse();
    }
    document.getElementById("reimburse-by").addEventListener("keydown", event => {
        if (event.key === "Enter") sendReimburse();
    });

    // the rejection email: the template with this receipt's values; {reason} follows the typed reason until
    // the admin edits the message
    let bodyTemplate = "";
    let bodyEdited = false;
    function openReject(receipt, item) {
        rejecting = { receipt, item };
        bodyTemplate = receipt.rejection.body;
        bodyEdited = false;
        document.getElementById("reject-summary").textContent = receipt.volunteer + " · " + receipt.amount + " · " + receipt.description;
        document.getElementById("reject-reason").value = "";
        document.getElementById("reject-subject").value = receipt.rejection.subject;
        document.getElementById("reject-body").value = bodyTemplate;
        document.getElementById("reject-email-fields").hidden = !receipt.volunteerHasEmail;
        document.getElementById("reject-send").hidden = !receipt.volunteerHasEmail;
        document.getElementById("reject-message").classList.add("hidden");
        rejectModal.classList.replace("hidden", "flex");
        document.getElementById("reject-reason").focus();
    }
    function closeReject() {
        rejectModal.classList.replace("flex", "hidden");
        rejecting = null;
    }
    document.getElementById("reject-reason").addEventListener("input", event => {
        if (!bodyEdited) document.getElementById("reject-body").value = bodyTemplate.replaceAll("{reason}", event.target.value.trim());
    });
    document.getElementById("reject-body").addEventListener("input", () => { bodyEdited = true; });

    async function sendReject(sendEmail) {
        const message = document.getElementById("reject-message");
        const reason = document.getElementById("reject-reason").value.trim();
        if (!reason) {
            message.textContent = "Give the reason of the rejection.";
            message.className = "text-sm text-red-600";
            return;
        }
        const buttons = [document.getElementById("reject-send"), document.getElementById("reject-silently")];
        buttons.forEach(button => (button.disabled = true));
        const response = await fetch("/admin/expenses/" + rejecting.receipt.id + "/reject", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                reason,
                sendEmail,
                subject: document.getElementById("reject-subject").value,
                body: document.getElementById("reject-body").value,
            }),
        });
        buttons.forEach(button => (button.disabled = false));
        const result = await response.json().catch(() => ({}));
        if (!response.ok) {
            message.textContent = result.message || "The receipt could not be rejected.";
            message.className = "text-sm text-red-600";
            return;
        }
        reviewed = true;
        rejecting.item.replaceWith(renderReceipt({ ...rejecting.receipt, ...result.receipt }));
        closeReject();
    }

    // --- the invitations to create an account
    document.querySelectorAll("[data-invite-volunteer]").forEach(button =>
        button.addEventListener("click", async () => {
            const sure = window.confirm(
                "Email " + button.dataset.volunteerName + " (" + button.dataset.volunteerEmail + ") a link to create their account?"
            );
            if (!sure) return;
            button.disabled = true;
            const response = await fetch("/admin/volunteers/" + button.dataset.inviteVolunteer + "/invite", { method: "POST" });
            const result = await response.json().catch(() => ({}));
            button.disabled = false;
            if (response.ok) {
                button.textContent = "✓ Invitation sent";
                button.classList.replace("bg-orange-500", "bg-green-600");
            } else {
                window.alert(result.message || "The invitation could not be sent.");
            }
        })
    );

    const VOLUNTEER_RECIPIENTS = { ALL: ${allRecipients}, CHECKED_IN: ${checkedInRecipients} };
    const VOLUNTEER_EMAIL_TITLES = { ALL: "Contact all volunteers", CHECKED_IN: "Contact checked-in volunteers" };
    const HAS_ACTIVE_EVENT = ${activeEvent != null};
    let volunteerAudience = null;

    function openVolunteerEmail(audience) {
        volunteerAudience = audience;
        const recipients = VOLUNTEER_RECIPIENTS[audience];
        document.getElementById("volunteer-email-title").textContent = VOLUNTEER_EMAIL_TITLES[audience];
        document.getElementById("volunteer-email-recipients").textContent =
            audience === "CHECKED_IN" && !HAS_ACTIVE_EVENT
                ? "There is no active event, so no checked-in volunteer."
                : recipients + " recipient(s), one email each.";
        document.getElementById("volunteer-email-subject").value = document.getElementById("email-default-" + audience + "-subject").value;
        document.getElementById("volunteer-email-body").value = document.getElementById("email-default-" + audience + "-body").value;
        const message = document.getElementById("volunteer-email-message");
        message.className = "text-sm mt-2 hidden";
        document.getElementById("volunteer-email-send").disabled = recipients === 0;
        document.getElementById("volunteer-email-cancel").disabled = false;
        const modal = document.getElementById("volunteer-email-modal");
        modal.classList.remove("hidden");
        modal.classList.add("flex");
    }

    function closeVolunteerEmail() {
        const modal = document.getElementById("volunteer-email-modal");
        modal.classList.add("hidden");
        modal.classList.remove("flex");
    }

    function showVolunteerEmailMessage(text, isError) {
        const message = document.getElementById("volunteer-email-message");
        message.textContent = text;
        message.className = "text-sm mt-2 " + (isError ? "text-red-600" : "text-green-700");
    }

    async function sendVolunteerEmail() {
        const sendButton = document.getElementById("volunteer-email-send");
        const subject = document.getElementById("volunteer-email-subject").value.trim();
        const body = document.getElementById("volunteer-email-body").value.trim();
        if (!subject || !body) {
            showVolunteerEmailMessage("Subject and message are required.", true);
            return;
        }
        sendButton.disabled = true;
        try {
            const response = await fetch("/admin/volunteers/send-email", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    audience: volunteerAudience,
                    subject: subject,
                    body: body,
                    throttled: document.getElementById("volunteer-email-throttled").checked,
                }),
            });
            const result = await response.json().catch(() => ({}));
            if (response.status === 201) {
                showVolunteerEmailMessage(result.count + " email(s) sent.", false);
            } else {
                showVolunteerEmailMessage(result.message || "Error while sending the emails.", true);
                sendButton.disabled = false;
            }
        } catch (error) {
            console.error("Error sending volunteer emails:", error);
            showVolunteerEmailMessage("An error occurred. Please try again.", true);
            sendButton.disabled = false;
        }
    }

    // --- check-in for the active event ---------------------------------------------------------
    document.querySelectorAll("[data-volunteer-checkin]").forEach(checkbox => {
        checkbox.addEventListener("change", async () => {
            const checked = checkbox.checked;
            checkbox.disabled = true;
            try {
                const response = await fetch("/admin/volunteers/" + checkbox.dataset.volunteerCheckin + "/checkin", {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ checked: checked }),
                });
                if (!response.ok) throw new Error("HTTP " + response.status);
            } catch (error) {
                console.error("Error during volunteer check-in:", error);
                checkbox.checked = !checked;
                alert("The check-in could not be saved. Please try again.");
            } finally {
                checkbox.disabled = false;
            }
        });
    });

    // --- CSV import ----------------------------------------------------------------------------
    function openCsvImport() {
        const modal = document.getElementById("csv-import-modal");
        modal.classList.remove("hidden");
        modal.classList.add("flex");
    }

    function closeCsvImport() {
        const modal = document.getElementById("csv-import-modal");
        modal.classList.add("hidden");
        modal.classList.remove("flex");
    }

    // --- the role of the volunteer; their sessions end, to sign in again with their new rights ---------------
    document.querySelectorAll("[data-volunteer-role]").forEach(select => {
        let previous = select.value;
        select.addEventListener("change", async () => {
            select.disabled = true;
            try {
                const response = await fetch("/admin/volunteers/" + select.dataset.volunteerRole + "/role", {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ role: select.value }),
                });
                if (!response.ok) throw new Error("HTTP " + response.status);
                previous = select.value;
                const plain = select.value === "VOLUNTEER";
                select.classList.toggle("border-purple-300", !plain);
                select.classList.toggle("bg-purple-50", !plain);
                select.classList.toggle("text-purple-800", !plain);
                select.classList.toggle("font-medium", !plain);
                select.classList.toggle("text-gray-600", plain);
            } catch (error) {
                console.error("Error while saving the role:", error);
                select.value = previous;
                alert("The role could not be saved. Please try again.");
            } finally {
                select.disabled = false;
            }
        });
    });

    // --- default workshop of the volunteer, for every event --------------------------------------
    document.querySelectorAll("[data-volunteer-default-workshop]").forEach(select => {
        let previous = select.value;
        select.addEventListener("change", async () => {
            select.disabled = true;
            try {
                const response = await fetch("/admin/volunteers/" + select.dataset.volunteerDefaultWorkshop + "/default-workshop", {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ workshopType: select.value === "" ? null : select.value }),
                });
                if (!response.ok) throw new Error("HTTP " + response.status);
                previous = select.value;
                select.classList.toggle("bg-teal-50", select.value !== "");
                select.classList.toggle("text-teal-800", select.value !== "");
                select.classList.toggle("border-teal-200", select.value !== "");
                select.classList.toggle("text-gray-500", select.value === "");
            } catch (error) {
                console.error("Error while saving the workshop:", error);
                select.value = previous;
                alert("The workshop could not be saved. Please try again.");
            } finally {
                select.disabled = false;
            }
        });
    });

    // --- meal chosen by an admin on behalf of the volunteer ----------------------------------------
    document.querySelectorAll("[data-volunteer-meal]").forEach(select => {
        let previous = select.value;
        select.addEventListener("change", async () => {
            select.disabled = true;
            try {
                const response = await fetch("/admin/volunteers/" + select.dataset.volunteerMeal + "/meal", {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ mealOptionId: select.value === "" ? null : Number(select.value) }),
                });
                if (!response.ok) throw new Error("HTTP " + response.status);
                previous = select.value;
                select.classList.remove("border-yellow-400", "bg-yellow-50", "text-yellow-800");
            } catch (error) {
                console.error("Error while saving the meal:", error);
                select.value = previous;
                alert("The meal could not be saved. Please try again.");
            } finally {
                select.disabled = false;
            }
        });
    });

    // --- delete --------------------------------------------------------------------------------
    document.querySelectorAll("[data-delete-volunteer]").forEach(button => {
        button.addEventListener("click", async () => {
            if (!confirm("Delete the volunteer " + button.dataset.volunteerName + " and their participation history?")) return;
            const response = await fetch("/admin/volunteers/" + button.dataset.deleteVolunteer, { method: "DELETE" });
            if (response.ok) {
                window.location.reload();
            } else {
                alert("The volunteer could not be deleted.");
            }
        });
    });

    // --- copy personal link ----------------------------------------------------------------------
    document.querySelectorAll("[data-copy-link]").forEach(button => {
        button.addEventListener("click", async () => {
            try {
                await navigator.clipboard.writeText(button.dataset.copyLink);
                button.textContent = "Copied!";
            } catch (error) {
                window.prompt("Personal link:", button.dataset.copyLink);
            }
            setTimeout(() => { button.textContent = "Copy link"; }, 1500);
        });
    });

    // --- search (case and accent insensitive) ------------------------------------------------------
    (function () {
        const input = document.getElementById("volunteer-search");
        const count = document.getElementById("volunteer-search-count");
        const empty = document.getElementById("volunteer-search-empty");
        const volunteers = document.querySelectorAll("[data-volunteer]");
        const normalize = text => (text || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
        input.addEventListener("input", () => {
            const query = normalize(input.value);
            let shown = 0;
            volunteers.forEach(volunteer => {
                const match = !query || normalize(volunteer.dataset.volunteer).includes(query);
                volunteer.hidden = !match;
                if (match) shown++;
            });
            // the titles of the parts (active event / others): only without a search
            document.querySelectorAll("[data-volunteer-part]").forEach(part => { part.hidden = !!query; });
            count.textContent = shown + " / " + volunteers.length + " volunteers";
            count.classList.toggle("hidden", !query);
            empty.classList.toggle("hidden", shown > 0 || volunteers.length === 0);
        });
    })();
</script>
`)
