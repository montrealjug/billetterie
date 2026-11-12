@import org.montrealjug.billetterie.ui.I18n
@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.entity.BookerFeedback
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.service.BookerFeedbackService.CheckedInChild

@param Event event
@param String signature
@param List<CheckedInChild> children
@param BookerFeedback feedback = null
@param boolean saved = false
@param boolean invalid = false

!{var currentRating = feedback != null ? feedback.getRating() : 0; }
!{var currentComment = feedback != null && feedback.getComment() != null ? feedback.getComment() : ""; }

@template.layouts.guest_layout(title = I18n.t("feedback.title"), content = @`
<div class="flex items-center justify-center">
    <div class="max-w-xl w-full rounded bg-white p-6 shadow-md space-y-4">
        <div>
            <h1 class="text-2xl font-bold">${event.title(I18n.isEnglish())}</h1>
            @if(event.getDate() != null)
                <p class="text-sm text-gray-500">${event.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}</p>
            @endif
        </div>
        @if(children.isEmpty())
            <p>${I18n.t("feedback.notAllowed")}</p>
            <p><a href="/bookings/${signature}" class="text-d4k-orange underline">${I18n.t("booking.mine")}</a></p>
        @else
            @if(saved)
                <p class="bg-green-100 text-green-800 px-3 py-2 rounded text-sm">${I18n.t("feedback.thanks")}</p>
            @endif
            @if(invalid)
                <p class="bg-red-100 text-red-800 px-3 py-2 rounded text-sm">${I18n.t("feedback.invalid")}</p>
            @endif
            <div class="text-sm text-gray-700">
                <p>${I18n.t("feedback.children")}</p>
                <ul class="list-disc">
                    @for(var child : children)
                        <li><b>${child.firstName()}</b> — ${child.workshop()}</li>
                    @endfor
                </ul>
            </div>
            <form method="POST" action="/bookings/${signature}/feedback/${event.getId()}" class="space-y-4">
                <fieldset>
                    <legend class="block text-gray-700 font-medium mb-2">${I18n.t("feedback.question")}</legend>
                    <%-- big touch targets: used on phones --%>
                    <div class="flex flex-row-reverse justify-end gap-1" role="radiogroup">
                        @for(int star = 5; star >= 1; star--)
                            <label class="cursor-pointer" title="${star}/5">
                                <input type="radio" name="rating" value="${star}" required class="sr-only peer" checked="${star == currentRating}">
                                <span class="text-4xl text-gray-300 peer-checked:text-yellow-500">★</span>
                                <span class="sr-only">${star} / 5</span>
                            </label>
                        @endfor
                    </div>
                </fieldset>
                <div>
                    <label for="comment" class="block text-gray-700 font-medium mb-2">${I18n.t("feedback.comment")}</label>
                    <textarea id="comment" name="comment" rows="5" maxlength="${BookerFeedback.MAX_COMMENT}"
                              placeholder="${I18n.t("feedback.placeholder")}"
                              class="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring focus:ring-blue-300">${currentComment}</textarea>
                </div>
                <button type="submit" class="w-full text-white bg-blue-600 hover:bg-blue-700 font-medium px-4 py-2 rounded-md">
                    ${I18n.t("form.submit")}
                </button>
            </form>
            <script>
                // the stars before the chosen one are lit too (the row is reversed for the css-only sibling trick)
                (function () {
                    const inputs = Array.from(document.querySelectorAll('input[name="rating"]'));
                    function paint() {
                        const checked = document.querySelector('input[name="rating"]:checked');
                        const value = checked ? Number(checked.value) : 0;
                        inputs.forEach(input => {
                            const star = input.nextElementSibling;
                            const lit = Number(input.value) <= value;
                            star.classList.toggle("text-yellow-500", lit);
                            star.classList.toggle("text-gray-300", !lit);
                        });
                    }
                    inputs.forEach(input => input.addEventListener("change", paint));
                    paint();
                })();
            </script>
        @endif
    </div>
</div>

`)
