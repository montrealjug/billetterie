@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.ui.Utils

@param String text

<%-- a "Français / English" text (the workshop titles): one part per language, shown by the language tab of the page
     (see `event_description.jte` and `style.css`); without " / " (outside parentheses), the text as it is --%>
!{var parts = Utils.bilingual(text); }
@if(parts != null)
${I18n.pick(parts[0], parts[1])}
@else
${text}
@endif
