@import java.util.List
@import org.montrealjug.billetterie.ui.EmailTemplatesController.TemplateRow

@param List<TemplateRow> rows

@template.layouts.admin_layout(title = "Email Templates", content = @`

<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">
        <p class="text-sm text-gray-600 mb-3">
            For each email, the subject and the texts before and after the generated content (children list, QR code, links) can be edited.
        </p>
        <ul class="divide-y divide-gray-200 border-t border-b border-gray-200">
            @for(TemplateRow row : rows)
                <li class="flex flex-wrap md:flex-nowrap items-center gap-x-4 gap-y-1 px-2 py-2 hover:bg-gray-50">
                    <div class="min-w-0 flex-1">
                        <p class="text-sm font-medium">
                            ${row.label()}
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
        </ul>
    </div>
</div>
`)
