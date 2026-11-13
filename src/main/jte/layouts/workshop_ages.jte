@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.ui.PresentationActivity

@param PresentationActivity activity

<%-- the ages of the workshop (its configuration, else the ones of its type), at the end of its title; nothing without ages --%>
@if(activity.minAge() != null || activity.maxAge() != null)
    <span class="inline-block align-middle whitespace-nowrap text-xs font-bold px-2 py-0.5 rounded-full bg-sky-100 text-sky-900" data-workshop-ages>
        @if(activity.minAge() != null && activity.maxAge() != null)
            ${I18n.t("workshop.ages", activity.minAge().toString(), activity.maxAge().toString())}
        @elseif(activity.minAge() != null)
            ${I18n.t("workshop.agesMin", activity.minAge().toString())}
        @else
            ${I18n.t("workshop.agesMax", activity.maxAge().toString())}
        @endif
    </span>
@endif
