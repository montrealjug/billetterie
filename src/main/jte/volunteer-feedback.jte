@import java.time.format.DateTimeFormatter
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.VolunteerParticipation

@param Event event
@param VolunteerParticipation participation = null
@param boolean saved = false

!{var currentRating = participation != null && participation.getFeedbackRating() != null ? participation.getFeedbackRating() : 0; }
!{var currentComment = participation != null && participation.getFeedbackComment() != null ? participation.getFeedbackComment() : ""; }

@template.layouts.admin_layout(title = "Feedback", volunteerSpace = true, content = @`
<div class="flex flex-col items-center">
    <div class="bg-white p-4 md:p-8 md:rounded md:shadow-md w-full max-w-xl">
        <h2 class="text-lg font-semibold text-gray-800">${event.getTitle()}</h2>
        @if(event.getDate() != null)
            <p class="text-sm text-gray-500">${event.getDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}</p>
        @endif
        @if(saved)
            <p class="mt-3 bg-green-100 text-green-800 px-3 py-2 rounded text-sm">Merci pour votre feedback ! / Thanks for your feedback!</p>
        @endif

        <form method="POST" action="/admin/volunteer-space/feedback/${event.getId()}" class="mt-4 space-y-4">
            <fieldset>
                <legend class="block text-gray-700 font-medium mb-2">Comment s'est passé votre atelier ? / How did your workshop go?
                    @if(participation != null && participation.getEffectiveWorkshopType() != null)
                        <span class="block mt-1 text-sm font-normal text-teal-800">👥 ${participation.getEffectiveWorkshopType().label()}</span>
                    @endif
                </legend>
                <%-- big touch targets: used on phones --%>
                <div class="flex flex-row-reverse justify-end gap-1" role="radiogroup">
                    @for(int star = 5; star >= 1; star--)
                        <label class="cursor-pointer" title="${star}/5">
                            <input type="radio" name="rating" value="${star}" required class="sr-only peer" checked="${star == currentRating}">
                            <span class="text-4xl text-gray-300 peer-checked:text-yellow-500 hover:text-yellow-400">★</span>
                            <span class="sr-only">${star} / 5</span>
                        </label>
                    @endfor
                </div>
            </fieldset>
            <div>
                <label for="comment" class="block text-gray-700 font-medium mb-2">Commentaire / Comment</label>
                <textarea id="comment" name="comment" rows="5" maxlength="2000"
                          placeholder="Ce qui a bien marché, ce qu'on peut améliorer… / What went well, what we can improve…"
                          class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">${currentComment}</textarea>
            </div>
            <button type="submit" class="w-full sm:w-auto bg-blue-600 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-700">
                Envoyer / Send
            </button>
        </form>
    </div>
</div>

<script>
    // the stars before the chosen one are lit too (the row is reversed for the css-only sibling trick)
    (function () {
        const labels = Array.from(document.querySelectorAll('input[name="rating"]')).map(input => input.closest("label"));
        function paint() {
            const checked = document.querySelector('input[name="rating"]:checked');
            const value = checked ? Number(checked.value) : 0;
            labels.forEach(label => {
                const star = label.querySelector("span");
                const lit = Number(label.querySelector("input").value) <= value;
                star.classList.toggle("text-yellow-500", lit);
                star.classList.toggle("text-gray-300", !lit);
            });
        }
        document.querySelectorAll('input[name="rating"]').forEach(input => input.addEventListener("change", paint));
        paint();
    })();
</script>
`)
