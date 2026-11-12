@import java.util.List
@import org.montrealjug.billetterie.ui.EmailTemplatesController.TemplateGroup
@import org.montrealjug.billetterie.ui.EmailTemplatesController.TemplateRow

@param List<TemplateGroup> groups

@template.layouts.admin_layout(title = "Email Templates", content = @`

<div class="flex flex-col items-center">
    <div class="w-full max-w-6xl flex flex-col gap-4 p-3 md:p-0">
        <p class="text-sm text-gray-600">
            For each email, the subject and the texts before and after the generated content (children list, QR code, links) can be edited.
            <span class="whitespace-nowrap"><span class="text-xs px-1.5 rounded bg-green-100 text-green-800">auto</span> sent by the site,</span>
            <span class="whitespace-nowrap"><span class="text-xs px-1.5 rounded bg-gray-100 text-gray-700">admin</span> sent from a button.</span>
        </p>
        @for(TemplateGroup group : groups)
            <%-- one card per moment: the emails in the order a parent or a volunteer gets them --%>
            <section class="bg-white md:rounded md:shadow-md overflow-hidden" data-email-group="${group.title()}">
                <header class="flex items-start gap-3 px-3 md:px-4 py-3 bg-orange-50 border-b border-orange-100">
                    <span class="text-2xl leading-none" aria-hidden="true">${group.icon()}</span>
                    <div>
                        <h2 class="font-semibold text-gray-900">${group.title()} <span class="text-sm font-normal text-gray-500">(${group.rows().size()})</span></h2>
                        @if(!group.subtitle().isBlank())
                            <p class="text-xs text-gray-600">${group.subtitle()}</p>
                        @endif
                    </div>
                </header>
                <ol class="divide-y divide-gray-100">
                    @for(TemplateRow row : group.rows())
                        <li class="flex flex-wrap md:flex-nowrap items-center gap-x-4 gap-y-1 px-3 md:px-4 py-2 hover:bg-gray-50">
                            <div class="min-w-0 flex-1">
                                <p class="text-sm font-medium">
                                    ${row.label()}
                                    @if(row.automatic())
                                        <span class="ml-1 text-xs px-1.5 rounded bg-green-100 text-green-800 font-normal">auto</span>
                                    @else
                                        <span class="ml-1 text-xs px-1.5 rounded bg-gray-100 text-gray-700 font-normal">admin</span>
                                    @endif
                                    @if(row.customized())
                                        <span class="ml-1 text-xs px-1.5 rounded bg-blue-100 text-blue-800 font-normal">customized</span>
                                    @endif
                                </p>
                                <p class="text-xs text-gray-500">${row.description()}</p>
                                <p class="text-xs text-gray-700 truncate" title="${row.subject()}">Subject: ${row.subject()}</p>
                            </div>
                            <a href="/admin/email-templates/${row.type().name()}"
                               class="shrink-0 bg-blue-500 text-white text-xs px-2.5 py-1 rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                                Edit
                            </a>
                        </li>
                    @endfor
                </ol>
            </section>
        @endfor
    </div>
</div>
`)
