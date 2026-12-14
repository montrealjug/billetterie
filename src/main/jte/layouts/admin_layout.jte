@import gg.jte.Content

@param String title
@param Content content
@param Content headerActions = null
@param boolean volunteerSpace = false

<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${title}</title>
    <!-- replace the tailwind tags with the following when tailwind build is activated -->
    <!-- link rel="stylesheet" href="/static/main.css" /-->
    <script src="https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4.3.5/dist/index.global.js"
            integrity="sha384-t+qLIxS5zM/KF99/doWY+dxTsavdvgayaZt8A9ntLsUjEkiXzYl5M3Ij8zVFPL9j"
            crossorigin="anonymous"></script>
    @template.layouts.csrf_script()
    <style type="text/tailwindcss">
        @theme {
            --color-d4k-orange: #f0690a;
        }
        @layer base {
            ol{
                list-style-type: decimal;
            }
            h3{
                @apply font-bold text-base mb-2;
            }
        }
    </style>
    <!-- favicons and co. -->
    <link rel="icon" type="image/png" href="/static/favicons/favicon-96x96.png" sizes="96x96" />
    <link rel="icon" type="image/svg+xml" href="/static/favicons/favicon.svg" />
    <link rel="shortcut icon" href="/static/favicons/favicon.ico" />
    <link rel="apple-touch-icon" sizes="180x180" href="/static/favicons/apple-touch-icon.png" />
    <link rel="manifest" href="/static/favicons/site.webmanifest" />
</head>
<body class="bg-gray-100 flex flex-col h-screen justify-between">
<%-- 3 zones: logo + app name (left), page title (centered), navigation + page actions (right) --%>
<header class="shadow-md p-2 md:p-4 bg-d4k-orange w-full grid grid-cols-1 lg:grid-cols-[1fr_auto_1fr] items-center gap-2 md:gap-4 text-white">
    <div class="flex items-center gap-4">
        <a href="https://www.devoxx4kids.org/quebec/" target="_blank" rel="noopener noreferrer" class="shrink-0">
            <img
                src="https://www.devoxx4kids.org/quebec/wp-content/uploads/sites/12/2014/06/D4K_QUEBEC_1000px.png"
                alt="Devoxx4Kids Québec logo"
                class="max-h-12 md:max-h-20 bg-white rounded-lg p-1 md:p-2 shadow-lg text-shadow-xs"
            />
        </a>
        <p class="text-lg md:text-3xl font-bold leading-tight">Billetterie Devoxx4Kids<br>Québec (${volunteerSpace ? "Bénévoles" : org.montrealjug.billetterie.security.CurrentUser.isAdmin() ? "Admin" : "Organisation"})</p>
    </div>
    <h1 class="text-lg md:text-2xl font-bold text-center">${title}</h1>
    <nav>
        <ul class="flex flex-wrap justify-center lg:justify-end gap-2">
            !{var isAdmin = org.montrealjug.billetterie.security.CurrentUser.isAdmin(); }
            !{var canManageEvents = org.montrealjug.billetterie.security.CurrentUser.canManageEvents(); }
            @if(headerActions != null && !volunteerSpace && canManageEvents)
                <li>${headerActions}</li>
            @endif
            <%-- short labels: the entries must fit on one line on desktop; a volunteer only has their space --%>
            <%-- the sections of the user's role: an organizer has the events and their space, an admin everything --%>
            @for(var entry : isAdmin && !volunteerSpace
                    ? java.util.List.of(
                        java.util.List.of("/admin/events", "Events"),
                        java.util.List.of("/admin/bookers", "Bookers"),
                        java.util.List.of("/admin/volunteers", "Volunteers"),
                        java.util.List.of("/admin/email-templates", "Emails"),
                        java.util.List.of("/admin/data", "Data"))
                    : canManageEvents
                    ? java.util.List.of(
                        java.util.List.of("/admin/events", "Events"),
                        java.util.List.of("/admin/volunteer-space", "Event of the day"),
                        java.util.List.of("/admin/volunteer-space/participation", "Ma participation"),
                        java.util.List.of("/admin/volunteer-space/expenses", "Notes de frais"))
                    : java.util.List.of(
                        java.util.List.of("/admin/volunteer-space", "Event of the day"),
                        java.util.List.of("/admin/volunteer-space/participation", "Ma participation"),
                        java.util.List.of("/admin/volunteer-space/expenses", "Notes de frais")))
                <li>
                    <a class="inline-block shadow-2xs font-semibold text-sm md:text-base px-2 py-1 md:px-3 md:py-2 rounded-md border-2 border-white hover:bg-white hover:text-d4k-orange"
                       href="${entry.get(0)}">${entry.get(1)}</a>
                </li>
            @endfor
            <li>
                <a class="inline-block shadow-2xs font-semibold text-sm md:text-base px-2 py-1 md:px-3 md:py-2 rounded-md border-2 border-white hover:bg-white hover:text-d4k-orange"
                    href="/">Main Site</a>
            </li>
            <li>
                <%-- a POST with the CSRF token: a link or an image of another site can't sign out --%>
                <form method="POST" action="/admin/logout" class="inline">
                    <button type="submit"
                            class="inline-block shadow-2xs font-semibold text-sm md:text-base px-2 py-1 md:px-3 md:py-2 rounded-md border-2 border-white hover:bg-white hover:text-d4k-orange cursor-pointer">Logout</button>
                </form>
            </li>
        </ul>
</nav>
</header>
<main class="grow-1 justify-start overflow-y-auto p-0 md:p-4 flex flex-col">
    ${content}
</main>
<footer class="bg-white p-4 flex justify-between text-gray-500 text-sm">
    <span>&copy;&nbsp;${java.time.LocalDate.now().getYear()}&nbsp;Devoxx4Kids Québec</span>
</footer>
</body>
<script type="text/javascript">
    document.addEventListener('DOMContentLoaded', function() {
        // highlight the current section (looked up by href: page actions can be added to the nav)
        const pathname = window.location.pathname
        const sections = ["/admin/volunteer-space/expenses", "/admin/volunteer-space", "/admin/events", "/admin/bookers", "/admin/volunteers", "/admin/email-templates", "/admin/data"];
        const section = sections.find(prefix => pathname.startsWith(prefix)) || null;
        if (section !== null) {
            const a = document.querySelector('header nav a[href="' + section + '"]');
            if (a) {
                a.classList.add("text-d4k-orange", "bg-white");
            }
        }
    });
</script>
</html>
