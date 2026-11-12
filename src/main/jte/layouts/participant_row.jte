@import org.montrealjug.billetterie.entity.ActivityParticipant
@import org.montrealjug.billetterie.service.ParticipantNoteService.NoteSummary

@param long eventId
@param long activityId
@param ActivityParticipant activityParticipant
@param boolean waiting
@param boolean volunteerView
<%-- the check-in box: the admins, and the moderators in the volunteer space --%>
@param boolean canCheckIn = false
@param NoteSummary noteSummary = null
@param boolean blacklisted = false

<%-- a child of a workshop in the events board: admin actions, or the volunteers' comment / report buttons --%>
!{var participant = activityParticipant.getParticipant(); }
!{var booker = participant.getBooker(); }
!{var childName = participant.getFirstName() + " " + participant.getLastName(); }
!{var bookerName = booker.getFirstName() + " " + booker.getLastName(); }
<%-- searched by name (and email for the admins): the volunteers never get the parents' email addresses,
     not even in the page source --%>
<li class="flex flex-wrap sm:flex-nowrap justify-between items-start gap-2 text-xs ${waiting ? "text-orange-600" : ""}"
    data-participant="${childName} ${bookerName}${volunteerView ? "" : " " + booker.getEmail()}">
    <span class="flex items-start gap-2 min-w-0">
        @if(!volunteerView || canCheckIn)
            @template.layouts.checkin_checkbox(activityId = activityId, activityParticipant = activityParticipant)
        @endif
        @if(!volunteerView)
            <%-- direct email to the parent, without template --%>
            <button type="button" data-email-booker="${booker.getEmail()}" data-event-id="${eventId}"
                    data-booker-name="${bookerName}" data-child="${childName}"
                    title="Email ${bookerName}" aria-label="Email ${bookerName}"
                    class="bg-gray-100 text-gray-700 px-1.5 py-0.5 text-xs rounded hover:bg-gray-200 focus:outline-none focus:ring">✉</button>
        @endif
        <span class="min-w-0">
            <span class="font-medium">${childName}</span>@if(activityParticipant.getConfirmationTime() != null)
                <%-- the parent confirmed that the child comes (email « Confirm presence ») --%>
                <span class="ml-1 inline-flex items-center gap-0.5 px-1.5 rounded-full bg-green-600 text-white text-[11px] font-bold align-middle" data-presence-confirmed
                      title="Presence confirmed by the parent on ${java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(org.montrealjug.billetterie.entity.Event.ZONE).format(activityParticipant.getConfirmationTime())}"
                      aria-label="Presence confirmed">✓ Confirmé</span>@endif, aged ${participant.getAge()}@if(waiting) (waiting)@endif
            @if(!volunteerView && noteSummary != null)
                <%-- one ⚠️ per open alert; the notes open in a popup --%>
                <button type="button" data-notes-participant="${participant.getId()}" data-child="${childName}"
                        title="${noteSummary.openAlerts()} open alert(s), ${noteSummary.notes()} note(s)"
                        class="ml-1 hover:underline">@if(noteSummary.openAlerts() > 0)${"⚠️".repeat((int) Math.min(noteSummary.openAlerts(), 5))}@else💬 ${noteSummary.notes()}@endif</button>
            @endif
            <%-- the check-ins: the admins, and in the volunteer space the workshop leads and the check-in volunteers --%>
            @if(!volunteerView || canCheckIn || org.montrealjug.billetterie.security.CurrentUser.isWorkshopLead())
                <span class="text-green-700 font-medium" data-checkin-badge hidden="${activityParticipant.getCheckInTime() == null}">· checked in</span>
            @endif
            @if(volunteerView)
                <span class="block text-gray-500">${bookerName}</span>
            @else
                <a href="/admin/bookers/${booker.getEmail()}" class="block hover:underline ${waiting ? "text-orange-800" : "text-gray-500"}">
                    @if(blacklisted)<span title="Blacklisted">⚫</span> @endif${bookerName} (${booker.getEmail()})
                </a>
            @endif
        </span>
    </span>
    <%-- on phones, the buttons always have their own line (same place on every row) --%>
    <span class="shrink-0 flex justify-end gap-1 ml-auto basis-full sm:basis-auto">
        @if(volunteerView && org.montrealjug.billetterie.security.CurrentUser.isWorkshopLead())
            <%-- comment and report: the workshop leads and above --%>
            <button type="button" data-note-participant="${participant.getId()}" data-child="${childName}" data-alert="false"
                    class="bg-gray-200 text-gray-800 px-2 py-0.5 text-xs rounded hover:bg-gray-300 focus:outline-none focus:ring">💬 Comment</button>
            <button type="button" data-note-participant="${participant.getId()}" data-child="${childName}" data-alert="true"
                    class="bg-orange-500 text-white px-2 py-0.5 text-xs rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-300">⚠️ Signaler</button>
        @elseif(!volunteerView && org.montrealjug.billetterie.security.CurrentUser.isAdmin())
            <button onclick="deleteParticipant(${participant.getId()})" data-activity-id="${activityId}"
                    class="bg-red-500 text-white px-2 py-0.5 text-xs rounded hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">
                Delete
            </button>
        @endif
    </span>
</li>
