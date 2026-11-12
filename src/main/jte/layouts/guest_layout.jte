@import org.montrealjug.billetterie.ui.I18n
@import gg.jte.Content

@param String title
@param Content content

<!DOCTYPE html>
<%-- the language of the page (see I18n); data-show-lang: the « French / English » contents show one part --%>
<html lang="${I18n.lang()}" data-show-lang="${I18n.lang()}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${title}</title>
    <link rel="stylesheet" href="/static/main.css" />
    <%--<script src="https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4"></script>
    <style type="text/tailwindcss">
        @theme {
            --color-d4k-orange: #f0690a;
        }
        @layer base {
            ol{
                @apply list-decimal mt-2;
            }
            li {
                @apply ml-6;
            }
            h3{
                @apply font-bold text-base mb-2;
            }
        }
    </style>--%>
    <!-- favicons and co. -->
    <link rel="icon" type="image/png" href="/static/favicons/favicon-96x96.png" sizes="96x96" />
    <link rel="icon" type="image/svg+xml" href="/static/favicons/favicon.svg" />
    <link rel="shortcut icon" href="/static/favicons/favicon.ico" />
    <link rel="apple-touch-icon" sizes="180x180" href="/static/favicons/apple-touch-icon.png" />
    <link rel="manifest" href="/static/favicons/site.webmanifest" />
</head>
<body class="bg-gray-100 flex flex-col h-svh max-h-svh justify-end-safe">
<header class="shadow-md p-2 pb-0 md:p-4 bg-d4k-orange w-full flex flex-col md:flex-row justify-between items-start text-white md:items-center gap-2">
    <a href="https://www.devoxx4kids.org/quebec/" target="_blank" rel="noopener noreferrer">
        <img
            src="https://www.devoxx4kids.org/quebec/wp-content/uploads/sites/12/2014/06/D4K_QUEBEC_1000px.png"
            alt="Devoxx4Kids Québec logo"
            class="max-h-20 bg-white rounded-lg p-1 shadow-lg object-scale-down w-full md:w-auto md:p-2"
        />
    </a>
    <p class="font-bold py-2 md:p-4 text-sm text-shadow-xs md:grow-1 md:text-2xl lg:text-3xl">Billetterie Devoxx4Kids Québec</p>
    <%-- the language of the site: one at a time --%>
    <nav class="flex items-center gap-1 text-sm font-semibold md:absolute md:top-8 md:right-28 absolute top-24 right-20" aria-label="${I18n.t("layout.language")}">
        <a href="?lang=fr" lang="fr" class="px-2 py-1 rounded-md border-2 border-white ${I18n.isEnglish() ? "hover:bg-white hover:text-d4k-orange" : "bg-white text-d4k-orange"}">FR</a>
        <a href="?lang=en" lang="en" class="px-2 py-1 rounded-md border-2 border-white ${I18n.isEnglish() ? "bg-white text-d4k-orange" : "hover:bg-white hover:text-d4k-orange"}">EN</a>
    </nav>
    <!-- TODO: remove admin link -->
    <a class="inline-block absolute top-24 right-2 md:top-8 md:p-2 text-xs shadow-2xs font-semibold p-1 rounded-md border-2 border-white hover:bg-white hover:text-d4k-orange md:text-xl"
       href="/admin/events">Admin</a>
</header>
<main class="grow-1 flex flex-col justify-start md:p-2 lg:p-4 overflow-hidden">
    ${content}
</main>
<footer class="bg-white p-2 flex justify-between items-center text-gray-500 text-xs md:p-4 md:text-sm">
    <span>&copy;&nbsp;${java.time.LocalDate.now().getYear()}&nbsp;Devoxx4Kids Québec</span>
    <ul class="flex flex-col text-right">
        <li><a href="#">${I18n.t("layout.privacy")}</a></li>
        <li><a href="#">${I18n.t("layout.terms")}</a></li>
    </ul>
</footer>
</body>
</html>
