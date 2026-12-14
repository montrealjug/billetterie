@import org.montrealjug.billetterie.entity.ActivityParticipant

@param Long activityId
@param ActivityParticipant activityParticipant

<%-- check-in toggle used in the admin event list; handled by the `data-checkin` script in events-list.jte --%>
!{var participant = activityParticipant.getParticipant(); }
<input type="checkbox"
       class="shrink-0 mt-0.5 h-4 w-4 accent-green-600 cursor-pointer"
       data-checkin
       data-activity-id="${activityId}"
       data-participant-id="${participant.getId()}"
       data-child-name="${participant.getFirstName()} ${participant.getLastName()}"
       checked="${activityParticipant.getCheckInTime() != null}"
       title="Check in"
       aria-label="Check in ${participant.getFirstName()} ${participant.getLastName()}">
