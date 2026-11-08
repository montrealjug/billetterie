@import org.montrealjug.billetterie.email.EmailModel.ExpenseReceiptEmail

@param ExpenseReceiptEmail context
@param org.montrealjug.billetterie.email.EmailTexts texts = org.montrealjug.billetterie.email.EmailTexts.NONE
!{var receipt = context.receipt(); }
@if(texts.hasIntro())$unsafe{texts.intro()}

@endif
Bénévole : $unsafe{receipt.firstName()} $unsafe{receipt.lastName()}@if(receipt.volunteerEmail() != null) ($unsafe{receipt.volunteerEmail()})@endif
Montant : $unsafe{receipt.amount()}
Date du reçu : $unsafe{receipt.receiptDate()}
Achat : $unsafe{receipt.description()}@if(receipt.event() != null)
Événement : $unsafe{receipt.event()}@endif
Reçu : en pièce jointe (PDF)

Valider ou refuser / Approve or reject: ${context.reviewLink()}@if(texts.hasOutro())

$unsafe{texts.outro()}@endif
