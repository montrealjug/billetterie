@import org.montrealjug.billetterie.email.EmailModel.ExpenseReceiptEmail

@param ExpenseReceiptEmail context
@param org.montrealjug.billetterie.email.EmailTexts texts = org.montrealjug.billetterie.email.EmailTexts.NONE
!{var receipt = context.receipt(); }
@template.layouts.email_html_layout(
title = texts.subject(),
h1 = "Note de frais / Expense",
mainContent = @`
  <table class="main-table" lang="fr-CA" xml:lang="fr-CA">
    <tbody>
    @if(texts.hasIntro())
    <tr>
      <td>$unsafe{texts.introHtml()}</td>
    </tr>
    @endif
    <tr>
      <td>
        <table style="border-collapse: collapse;">
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Bénévole</td><td>${receipt.firstName()} ${receipt.lastName()}@if(receipt.volunteerEmail() != null) (${receipt.volunteerEmail()})@endif</td></tr>
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Montant</td><td><strong>${receipt.amount()}</strong></td></tr>
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Date du reçu</td><td>${receipt.receiptDate()}</td></tr>
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Achat</td><td>${receipt.description()}</td></tr>
          @if(receipt.event() != null)
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Événement</td><td>${receipt.event()}</td></tr>
          @endif
          <tr><td style="padding: 2px 12px 2px 0; color: #777;">Reçu</td><td>en pièce jointe (PDF)</td></tr>
        </table>
      </td>
    </tr>
    <tr>
      <td>
        <a href="${context.reviewLink()}" style="display: inline-block; padding: 8px 16px; background: #f0690a; color: #ffffff; text-decoration: none; border-radius: 6px;">Valider ou refuser / Approve or reject</a>
      </td>
    </tr>
    @if(texts.hasOutro())
    <tr>
      <td>$unsafe{texts.outroHtml()}</td>
    </tr>
    @endif
    <!-- ghost line to avoid a strange border in Outlook classic 🤷-->
    <tr>
      <td style="padding: 0; line-height: 1em;">&nbsp;</td>
    </tr>
    </tbody>
  </table>
`)
