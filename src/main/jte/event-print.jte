@import java.time.LocalTime
@import java.time.format.DateTimeFormatter
@import java.util.List
@import gg.jte.support.ForSupport
@import org.montrealjug.billetterie.entity.Activity
@import org.montrealjug.billetterie.entity.ActivityParticipant
@import org.montrealjug.billetterie.entity.Event

@param Event event
@param List<Activity> activities

!{var time = DateTimeFormatter.ofPattern("H:mm"); }
<%-- standalone page (no admin layout), plain css: reliable on paper --%>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${event.getTitle()} — participants</title>
    <style>
        * { box-sizing: border-box; }
        body { font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; color: #111; margin: 24px; font-size: 12px; }
        h1 { font-size: 20px; margin: 0; }
        .meta { color: #555; margin: 2px 0 16px; }
        .toolbar { display: flex; gap: 8px; margin-bottom: 16px; }
        .toolbar button, .toolbar a { font: inherit; padding: 6px 12px; border: 1px solid #999; border-radius: 4px; background: #fff; color: #111; text-decoration: none; cursor: pointer; }
        .toolbar button { background: #111; color: #fff; border-color: #111; }
        .period { font-size: 15px; margin: 20px 0 6px; padding-bottom: 2px; border-bottom: 2px solid #111; text-transform: uppercase; letter-spacing: .05em; }
        .activity { break-inside: avoid; page-break-inside: avoid; margin-bottom: 18px; }
        .activity h3 { font-size: 13px; margin: 0 0 2px; }
        .activity .counts { color: #555; margin-bottom: 4px; }
        table { width: 100%; border-collapse: collapse; }
        th, td { border: 1px solid #bbb; padding: 3px 5px; text-align: left; vertical-align: top; }
        th { background: #f0f0f0; font-weight: 600; }
        td.box, th.box { width: 22px; text-align: center; }
        td.num, th.num { width: 26px; text-align: right; color: #555; }
        td.age, th.age { width: 40px; }
        .box span { display: inline-block; width: 12px; height: 12px; border: 1.5px solid #111; vertical-align: middle; }
        .box .checked { background: #111; }
        .waiting-title { margin: 6px 0 2px; font-weight: 600; }
        .waiting td { color: #444; }
        .empty { color: #777; font-style: italic; }
        .notes td { height: 20px; }
        @page { margin: 12mm; }
        @media print {
            body { margin: 0; }
            .toolbar { display: none; }
            th { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
        }
    </style>
    <link rel="icon" type="image/png" href="/static/favicons/favicon-96x96.png" sizes="96x96" />
    <link rel="icon" type="image/svg+xml" href="/static/favicons/favicon.svg" />
</head>
<body>
<div class="toolbar">
    <button type="button" onclick="window.print()">🖨 Imprimer / Print</button>
    <a href="/admin/events">&larr; Events</a>
</div>

<h1>${event.getTitle()}</h1>
<p class="meta">
    @if(event.getDate() != null)${event.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}@endif
    @if(event.getLocation() != null && !event.getLocation().isBlank()) · ${event.getLocation()}@endif
    · ${activities.size()} ateliers / workshops
</p>

!{String currentPeriod = null; }
@for(Activity activity : activities)
    !{var start = activity.getStartTime() == null ? null : activity.getStartTime().toLocalTime(); }
    !{var period = start == null ? "—" : start.isBefore(LocalTime.NOON) ? "Matin / Morning" : "Après-midi / Afternoon"; }
    @if(!period.equals(currentPeriod))
        <h2 class="period">${period}</h2>
        !{currentPeriod = period; }
    @endif
    !{var seated = activity.getNonWaitingParticipants(); }
    !{var waiting = activity.getWaitingParticipants(); }
    <section class="activity">
        <h3>@if(start != null)${start.format(time)} · @endif${activity.getTitle()}</h3>
        <p class="counts">${seated.size()}/${activity.getMaxParticipants()} places / seats · ${waiting.size()}/${activity.getMaxWaitingQueue()} en attente / waiting</p>
        <table>
            <thead>
            <tr>
                <th class="box" title="Présent / Checked in">✓</th>
                <th class="num">#</th>
                <th>Enfant / Child</th>
                <th class="age">Âge</th>
                <th>Parent</th>
                <th>Courriel / Email</th>
            </tr>
            </thead>
            <tbody>
            @if(seated.isEmpty())
                <tr><td colspan="6" class="empty">Aucun inscrit / No participant</td></tr>
            @endif
            @for(var entry : ForSupport.of(seated))
                !{ActivityParticipant ap = entry.get(); }
                <tr>
                    <td class="box"><span class="${ap.getCheckInTime() != null ? "checked" : ""}"></span></td>
                    <td class="num">${entry.getIndex() + 1}</td>
                    <td>${ap.getParticipant().getFirstName()} ${ap.getParticipant().getLastName()}</td>
                    <td class="age">${ap.getParticipant().getAge()}</td>
                    <td>${ap.getParticipant().getBooker().getFirstName()} ${ap.getParticipant().getBooker().getLastName()}</td>
                    <td>${ap.getParticipant().getBooker().getEmail()}</td>
                </tr>
            @endfor
            </tbody>
        </table>
        @if(!waiting.isEmpty())
            <p class="waiting-title">Liste d'attente / Waiting list (dans l'ordre / in order)</p>
            <table class="waiting">
                <tbody>
                @for(var entry : ForSupport.of(waiting))
                    !{ActivityParticipant ap = entry.get(); }
                    <tr>
                        <td class="box"><span class="${ap.getCheckInTime() != null ? "checked" : ""}"></span></td>
                        <td class="num">${entry.getIndex() + 1}</td>
                        <td>${ap.getParticipant().getFirstName()} ${ap.getParticipant().getLastName()}</td>
                        <td class="age">${ap.getParticipant().getAge()}</td>
                        <td>${ap.getParticipant().getBooker().getFirstName()} ${ap.getParticipant().getBooker().getLastName()}</td>
                        <td>${ap.getParticipant().getBooker().getEmail()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        @endif
        <%-- a few empty lines for walk-ins written on paper --%>
        <table class="notes" style="margin-top: 4px;">
            <tbody>
            <tr><td class="box"><span></span></td><td></td></tr>
            <tr><td class="box"><span></span></td><td></td></tr>
            </tbody>
        </table>
    </section>
@endfor
</body>
</html>
