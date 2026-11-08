@import org.montrealjug.billetterie.email.EmailModel.BookerMessageEmail

@param BookerMessageEmail context
@param org.montrealjug.billetterie.email.EmailTexts texts = org.montrealjug.billetterie.email.EmailTexts.NONE
$unsafe{context.bodyText()}@if(context.withRegistrationLink())

Gérer votre inscription / Manage your booking: ${context.registrationLink()}@endif@if(texts.hasOutro())

$unsafe{texts.outro()}@endif
