@import org.montrealjug.billetterie.email.EmailModel.VolunteerMessageEmail

@param VolunteerMessageEmail context
@param org.montrealjug.billetterie.email.EmailTexts texts = org.montrealjug.billetterie.email.EmailTexts.NONE
@template.layouts.email_html_layout(
title = context.subjectOverride().orElse("Devoxx4Kids Québec"),
h1 = "Devoxx4Kids Québec",
mainContent = @`
  <table class="main-table" lang="fr-CA" xml:lang="fr-CA">
    <tbody>
    <tr>
      <td>$unsafe{context.bodyHtml()}</td>
    </tr>
    <tr>
      <td>
        <a href="${context.personalLink()}" style="display: inline-block; padding: 8px 16px; background: #f0690a; color: #ffffff; text-decoration: none; border-radius: 6px;">${context.linkLabel()}</a>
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
