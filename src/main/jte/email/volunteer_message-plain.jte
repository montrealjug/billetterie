@import org.montrealjug.billetterie.email.EmailModel.VolunteerMessageEmail

@param VolunteerMessageEmail context
@param org.montrealjug.billetterie.email.EmailTexts texts = org.montrealjug.billetterie.email.EmailTexts.NONE
$unsafe{context.bodyText()}

${context.linkLabel()}: ${context.personalLink()}@if(texts.hasOutro())

$unsafe{texts.outro()}@endif
