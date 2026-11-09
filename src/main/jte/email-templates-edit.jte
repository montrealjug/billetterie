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
        @if(type.isAdminMessage())
            <p class="mb-3 bg-blue-50 border border-blue-200 text-blue-900 px-3 py-2 rounded text-sm">
                This is the default message of the sending popup: it can still be changed before each sending.
            </p>
        @endif

        <div class="grid gap-6 lg:grid-cols-2">
            <form method="POST" action="/admin/email-templates/${type.name()}" class="space-y-3 min-w-0">
                <div>
                    <label for="subject" class="block text-sm font-medium text-gray-700">Subject</label>
                    <input type="text" id="subject" name="subject" required value="${texts.subject()}"
                           class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
                </div>
                <div>
                    <label for="heading" class="block text-sm font-medium text-gray-700">Heading <span class="font-normal text-gray-500">(the big title of the email)</span></label>
                    <input type="text" id="heading" name="heading" value="${texts.heading()}"
                           class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm focus:outline-none focus:ring focus:ring-blue-300">
                </div>
                <div>
                    <label for="body" class="block text-sm font-medium text-gray-700">Email</label>
                    <textarea id="body" name="body" rows="20" required
                              class="w-full px-3 py-1.5 border border-gray-300 rounded text-sm font-mono focus:outline-none focus:ring focus:ring-blue-300">${texts.body()}</textarea>
                </div>
                <%-- how to write an email: the syntax of EmailBody --%>
                <div class="text-xs text-gray-600 bg-gray-50 border border-gray-200 rounded p-3 space-y-1">
                    <p>
                        <span class="font-medium">Variables</span>, replaced by their value:
                        @for(var variable : ForSupport.of(type.variables()))
                            <code class="bg-white border border-gray-200 px-1 rounded">{${variable.get()}}</code>@if(!variable.isLast()) @endif
                        @endfor
                    </p>
                    @if(!type.blocks().isEmpty())
                        <p>
                            <span class="font-medium">Lists</span>, alone on their line:
                            @for(var block : ForSupport.of(type.blocks()))
                                <code class="bg-white border border-gray-200 px-1 rounded">{${block.get()}}</code>@if(!block.isLast()) @endif
                            @endfor
                        </p>
                    @endif
                    <p><span class="font-medium">Button</span>, alone on its line: <code class="bg-white border border-gray-200 px-1 rounded">[Text of the button]({link})</code></p>
                    <p><span class="font-medium">Bold</span>: <code class="bg-white border border-gray-200 px-1 rounded">**words**</code> · <span class="font-medium">Alert</span>, a line starting with <code class="bg-white border border-gray-200 px-1 rounded">!! IMPORTANT : the text</code> (title orange and bigger, text bold)</p>
                    <p><span class="font-medium">Separator</span> (e.g. before the English version): a line with <code class="bg-white border border-gray-200 px-1 rounded">---</code> · an empty line starts a new paragraph.</p>
                </div>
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
                        class="w-full h-[40rem] border border-gray-300 rounded bg-white"></iframe>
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
                <div><dt class="font-medium">Heading</dt><dd class="whitespace-pre-wrap text-gray-600">${defaults.heading()}</dd></div>
                <div><dt class="font-medium">Email</dt><dd class="whitespace-pre-wrap text-gray-600 font-mono">${defaults.body()}</dd></div>
            </dl>
        </details>
    </div>
</div>

<script>
    // show the preview of the current texts on load
    document.querySelector('button[formtarget="email-preview"]').click();
</script>
`)
