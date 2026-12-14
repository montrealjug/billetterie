@param String subject
@param String heading
@param org.montrealjug.billetterie.email.EmailBody.Rendered body
@param String unsubscribeLink = null
$unsafe{body.plain()}@if(unsubscribeLink != null)

---
Se désabonner / Unsubscribe : $unsafe{unsubscribeLink}@endif
