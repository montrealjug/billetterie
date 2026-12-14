@param String subject
@param String heading
@param org.montrealjug.billetterie.email.EmailBody.Rendered body
@param String unsubscribeLink = null
<%-- every email: its body is written by the admins (Emails page), escaped and laid out by `EmailBody` --%>
@template.layouts.email_html_layout(
title = subject,
h1 = heading,
unsubscribeLink = unsubscribeLink,
mainContent = @`
  <table class="main-table" lang="fr-CA" xml:lang="fr-CA">
    <tbody>
    $unsafe{body.html()}
    <!-- ghost line to avoid a strange border in Outlook classic 🤷-->
    <tr>
      <td style="padding: 0; line-height: 1em;">&nbsp;</td>
    </tr>
    </tbody>
  </table>
`)
