@import gg.jte.support.ForSupport
@import org.montrealjug.billetterie.email.EmailModel.EmailType
@import org.montrealjug.billetterie.email.EmailTexts

@param EmailType type
@param String label
@param String description
@param EmailTexts texts
@param EmailTexts defaults
@param boolean customized
@param boolean saved = false

@template.layouts.admin_layout(title = "Email: " + label, content = @`

<div class="flex flex-col items-center">
    <div class="bg-white p-3 md:p-6 md:rounded md:shadow-md w-full max-w-6xl">
        <div class="flex flex-wrap items-center justify-between gap-2 mb-3">
            <p class="text-sm text-gray-600">${description}</p>
            <a href="/admin/email-templates" class="text-sm text-blue-600 hover:underline">&larr; All emails</a>
        </div>
        @if(saved)
            <p class="mb-3 bg-green-100 text-green-800 px-3 py-2 rounded text-sm">Saved. The next emails will use these texts.</p>
        @endif

        <div class="grid gap-6 lg:grid-cols-2">
            <form method="POST" action="/admin/email-templates/${type.name()}" class="space-y-3">
                <div>
                    <label for="subject" class="block text-sm font-medium text-gray-700">Subject</label>
                    <input type="text" id="subject" name="subject" required value="${texts.subject()}"
                           class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
                </div>
                <div>
                    <label for="intro" class="block text-sm font-medium text-gray-700">
                        ${type.isAdminMessage() ? "Default message" : "Text before the content"}
                    </label>
                    <textarea id="intro" name="intro" rows="8"
                              class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300">${texts.intro()}</textarea>
                </div>
                <div>
                    <label for="outro" class="block text-sm font-medium text-gray-700">
                        ${type.isAdminMessage() ? "Signature" : "Text after the content"}
                    </label>
                    <textarea id="outro" name="outro" rows="4"
                              class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300">${texts.outro()}</textarea>
                </div>
                <p class="text-xs text-gray-500">
                    Variables:
                    @for(var variable : ForSupport.of(type.variables()))
                        <code class="bg-gray-100 px-1 rounded">{${variable.get()}}</code>@if(!variable.isLast()) @endif
                    @endfor
                    · Empty texts are not shown.
                </p>
                <div class="flex flex-wrap gap-2">
                    <button type="submit"
                            class="bg-blue-500 text-white text-sm px-3 py-1.5 rounded hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                        Save
                    </button>
                    <button type="submit" formaction="/admin/email-templates/${type.name()}/preview" formtarget="email-preview"
                            class="bg-gray-200 text-gray-800 text-sm px-3 py-1.5 rounded hover:bg-gray-300 focus:outline-none focus:ring">
                        Preview
                    </button>
                </div>
            </form>

            <div class="min-w-0">
                <p class="text-sm font-medium text-gray-700 mb-1">Preview <span class="font-normal text-gray-500">(sample data, not saved)</span></p>
                <iframe name="email-preview" title="Email preview" sandbox
                        class="w-full h-[32rem] border border-gray-300 rounded bg-white"></iframe>
            </div>
        </div>

        @if(customized)
            <form method="POST" action="/admin/email-templates/${type.name()}/reset" class="mt-4"
                  onsubmit="return confirm('Go back to the default texts? Your changes will be lost.');">
                <button type="submit" class="text-sm text-red-600 hover:underline">Reset to the default texts</button>
            </form>
        @endif
        <details class="mt-4 text-sm">
            <summary class="cursor-pointer text-gray-600">Default texts</summary>
            <dl class="mt-2 space-y-2 text-xs">
                <div><dt class="font-medium">Subject</dt><dd class="whitespace-pre-wrap text-gray-600">${defaults.subject()}</dd></div>
                <div><dt class="font-medium">Before</dt><dd class="whitespace-pre-wrap text-gray-600">${defaults.intro().isEmpty() ? "(empty)" : defaults.intro()}</dd></div>
                <div><dt class="font-medium">After</dt><dd class="whitespace-pre-wrap text-gray-600">${defaults.outro().isEmpty() ? "(empty)" : defaults.outro()}</dd></div>
            </dl>
        </details>
    </div>
</div>

<script>
    // show the preview of the current texts on load
    document.querySelector('button[formtarget="email-preview"]').click();
</script>
`)
