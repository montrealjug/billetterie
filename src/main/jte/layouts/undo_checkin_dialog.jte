<%-- asks before a check-in is removed: a tap by mistake on a checked child must not undo their check-in.
     `confirmUndoCheckIn(name)` resolves to true only on « Undo check-in »; « Keep checked in » is the default button.
     Inline styles: used by the admin pages and by the check-in page (guest layout, precompiled CSS). --%>
<dialog id="undo-checkin-dialog" aria-labelledby="undo-checkin-title"
        style="margin: auto; max-width: 24rem; width: calc(100% - 2rem); border: 0; border-radius: 0.5rem; padding: 1.25rem; box-shadow: 0 10px 25px rgba(0,0,0,.25);">
    <form method="dialog">
        <h2 id="undo-checkin-title" style="font-size: 1.05rem; font-weight: 600; color: #1f2937; margin: 0 0 .5rem;">Undo the check-in?</h2>
        <p style="font-size: .9rem; color: #374151; margin: 0 0 1rem;">
            <b data-undo-checkin-name></b> is checked in. Undo only if they did not come.
        </p>
        <div style="display: flex; flex-wrap: wrap; justify-content: flex-end; gap: .5rem;">
            <button value="cancel" autofocus
                    style="padding: .5rem .9rem; border-radius: .375rem; border: 0; background: #16a34a; color: #fff; font-weight: 600; cursor: pointer;">
                Keep checked in
            </button>
            <button value="undo"
                    style="padding: .5rem .9rem; border-radius: .375rem; border: 1px solid #fca5a5; background: #fff; color: #dc2626; cursor: pointer;">
                Undo check-in
            </button>
        </div>
    </form>
</dialog>
<style>
    #undo-checkin-dialog::backdrop { background: rgba(17, 24, 39, .5); }
</style>
<script>
    window.confirmUndoCheckIn = name => new Promise(resolve => {
        const dialog = document.getElementById("undo-checkin-dialog");
        dialog.querySelector("[data-undo-checkin-name]").textContent = name || "This child";
        dialog.returnValue = "";
        dialog.addEventListener("close", () => resolve(dialog.returnValue === "undo"), { once: true });
        dialog.showModal();
    });
</script>
