@import java.time.format.DateTimeFormatter
@import java.util.List
@import org.montrealjug.billetterie.entity.Event
@import org.montrealjug.billetterie.entity.ExpenseReceipt

@param List<ExpenseReceipt> receipts
@param List<Event> events
@param Long activeEventId = null
@param boolean sent = false
@param String error = null
@param int maxFileBytes
@param String receiptsEmail = ""

!{var dates = DateTimeFormatter.ofPattern("dd/MM/yyyy"); }
!{var money = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.CANADA_FRENCH); }

@template.layouts.admin_layout(title = "Notes de frais", volunteerSpace = true, content = @`
<div class="w-full max-w-3xl mx-auto bg-white md:rounded md:shadow-md p-4 md:p-6 space-y-6">

    @if(sent)
        <p class="bg-green-100 text-green-800 px-3 py-2 rounded text-sm" role="status">
            Reçu envoyé, merci ! Un admin va le vérifier. / Receipt sent, thank you! An admin will review it.
        </p>
    @endif
    @if(error != null)
        <p class="bg-red-100 text-red-700 px-3 py-2 rounded text-sm" role="alert">${error}</p>
    @endif

    <section class="space-y-4">
        <h2 class="text-xl font-semibold">Envoyer un reçu / Send a receipt</h2>

        <%-- what a receipt must show: the most common reason of a rejection --%>
        <div class="border-l-4 border-orange-500 bg-orange-50 px-4 py-3 text-sm text-gray-800 space-y-2">
            <p class="font-semibold">📸 La photo doit montrer le reçu complet et détaillé :</p>
            <ul class="list-disc pl-5">
                <li>le nom du commerce et la date ;</li>
                <li>chaque article acheté ;</li>
                <li>le sous-total, la <b>TPS</b> et la <b>TVQ</b>, et le total.</li>
            </ul>
            <p class="font-semibold text-red-700">Un relevé bancaire, une ligne de compte ou un reçu de carte de crédit ne suffit pas : il sera refusé.</p>
            <p class="text-gray-600">The photo must show the complete, itemized receipt: the store and the date, every item,
                the subtotal, the GST and QST, and the total. A bank statement, an account line or a credit card slip is not
                enough and will be rejected.</p>
        </div>

        <form method="POST" action="/admin/volunteer-space/expenses" enctype="multipart/form-data" class="space-y-4" id="expense-form">
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                    <label for="amount" class="block text-sm text-gray-700 mb-1">Montant total ($) / Total amount</label>
                    <input type="number" id="amount" name="amount" required min="0.01" max="5000" step="0.01" inputmode="decimal"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
                </div>
                <div>
                    <label for="purchaseDate" class="block text-sm text-gray-700 mb-1">Date du reçu / Receipt date</label>
                    <input type="date" id="purchaseDate" name="purchaseDate" required max="${java.time.LocalDate.now(Event.ZONE).toString()}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
                </div>
            </div>
            <div>
                <label for="description" class="block text-sm text-gray-700 mb-1">Qu'avez-vous acheté ? / What did you buy?</label>
                <input type="text" id="description" name="description" required maxlength="300"
                       placeholder="Collations pour l'atelier robotique / Snacks for the robotics workshop"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
            </div>
            <div>
                <label for="eventId" class="block text-sm text-gray-700 mb-1">Événement / Event</label>
                <select id="eventId" name="eventId"
                        class="w-full px-3 py-2 border border-gray-300 rounded-md bg-white focus:ring focus:ring-orange-300 focus:outline-none">
                    <option value="">Aucun / None</option>
                    @for(var event : events)
                        <option value="${event.getId()}" selected="${activeEventId != null && event.getId() == activeEventId}">${event.getTitle()}@if(event.getDate() != null) · ${event.getDate().format(dates)}@endif</option>
                    @endfor
                </select>
            </div>
            <div>
                <label for="file" class="block text-sm text-gray-700 mb-1">Photo du reçu (ou PDF) / Photo of the receipt (or PDF)</label>
                <input type="file" id="file" name="file" required accept="image/jpeg,image/png,image/webp,application/pdf"
                       class="block w-full text-sm text-gray-700 file:mr-3 file:px-3 file:py-2 file:rounded-md file:border-0 file:bg-orange-100 file:text-orange-800">
                <p class="text-xs text-gray-500 mt-1" id="file-help">10 Mo maximum. Les photos sont réduites avant l'envoi. / 10 MB max. Photos are resized before sending.</p>
                <p class="text-xs text-gray-500 mt-1">📧 Le reçu est obligatoire. Il n'est pas gardé par le site : il est envoyé directement par courriel à <b>${receiptsEmail}</b>. / The receipt is required. It is not kept by the site: it is emailed directly to <b>${receiptsEmail}</b>.</p>
                <img id="file-preview" alt="Aperçu du reçu / Receipt preview" class="mt-2 max-h-64 rounded border border-gray-200" hidden>
            </div>
            <button type="submit" id="expense-submit"
                    class="w-full sm:w-auto text-white bg-d4k-orange px-4 py-2 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-600">
                Envoyer le reçu / Send the receipt
            </button>
        </form>
    </section>

    <section class="space-y-3">
        <h2 class="text-xl font-semibold">Mes reçus / My receipts</h2>
        @if(receipts.isEmpty())
            <p class="text-gray-600 text-sm">Aucun reçu envoyé pour le moment. / No receipt sent yet.</p>
        @else
            <ul class="divide-y divide-gray-200 border border-gray-200 rounded">
                @for(var receipt : receipts)
                    <li class="p-3 flex flex-wrap items-start justify-between gap-2">
                        <div class="min-w-0">
                            <p class="font-medium">${money.format(receipt.getAmount())} · ${receipt.getDescription()}</p>
                            <p class="text-xs text-gray-500">
                                ${receipt.getPurchaseDate().format(dates)}@if(receipt.getEvent() != null) · ${receipt.getEvent().getTitle()}@endif
                                · 📧 reçu envoyé par courriel / receipt emailed
                            </p>
                            @if(receipt.isReimbursed())
                                <p class="text-sm text-blue-800 mt-1">💸 Remboursé par ${receipt.getReimbursedBy()} le ${receipt.getReimbursedTime().atZone(Event.ZONE).format(dates)} / Reimbursed</p>
                            @endif
                            @if(receipt.getStatus() == ExpenseReceipt.Status.REJECTED && receipt.getRejectionReason() != null)
                                <p class="text-sm text-red-700 mt-1">${receipt.getRejectionReason()}</p>
                            @endif
                        </div>
                        @if(receipt.isReimbursed())
                            <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-blue-100 text-blue-800">💸 Remboursé / Reimbursed</span>
                        @elseif(receipt.getStatus() == ExpenseReceipt.Status.PENDING)
                            <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-yellow-100 text-yellow-800">⏳ À valider / Pending</span>
                        @elseif(receipt.getStatus() == ExpenseReceipt.Status.APPROVED)
                            <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-green-100 text-green-800">✓ Validé, à rembourser / Approved</span>
                        @else
                            <span class="shrink-0 text-xs px-2 py-0.5 rounded bg-red-100 text-red-700">✗ Refusé / Rejected</span>
                        @endif
                    </li>
                @endfor
            </ul>
        @endif
    </section>
</div>

<script>
    // the photos are resized (2000 px max.) and re-encoded as JPEG before sending: lighter on a phone connection,
    // and without their metadata (the GPS position of the photo)
    (() => {
        const maxBytes = ${maxFileBytes};
        const input = document.getElementById("file");
        const preview = document.getElementById("file-preview");
        const help = document.getElementById("file-help");
        const submit = document.getElementById("expense-submit");

        async function shrink(file) {
            const bitmap = await createImageBitmap(file);
            const scale = Math.min(1, 2000 / Math.max(bitmap.width, bitmap.height));
            const canvas = document.createElement("canvas");
            canvas.width = Math.round(bitmap.width * scale);
            canvas.height = Math.round(bitmap.height * scale);
            canvas.getContext("2d").drawImage(bitmap, 0, 0, canvas.width, canvas.height);
            const blob = await new Promise(resolve => canvas.toBlob(resolve, "image/jpeg", 0.85));
            return new File([blob], file.name.replace(/\.[^.]+$/, "") + ".jpg", { type: "image/jpeg" });
        }

        input.addEventListener("change", async () => {
            const file = input.files[0];
            preview.hidden = true;
            input.setCustomValidity("");
            if (!file) return;
            let chosen = file;
            if (file.type.startsWith("image/")) {
                submit.disabled = true;
                try {
                    chosen = await shrink(file);
                    const transfer = new DataTransfer();
                    transfer.items.add(chosen);
                    input.files = transfer.files;
                } catch (e) {
                    // a format the browser can't draw: sent as is, checked by the server
                    chosen = file;
                } finally {
                    submit.disabled = false;
                }
                preview.src = URL.createObjectURL(chosen);
                preview.hidden = false;
            }
            if (chosen.size > maxBytes) {
                input.setCustomValidity("Fichier trop gros (10 Mo max.) / File too big (10 MB max.)");
                input.reportValidity();
            }
            help.textContent = chosen.name + " · " + Math.ceil(chosen.size / 1024) + " Ko";
        });
    })();
</script>
`)
