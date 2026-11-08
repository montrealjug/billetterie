<%-- renders a volunteer's note (json of NoteView) for the admins, with "Mark as handled" on an open alert;
     shared by the events and bookers pages. The texts are inserted as text, never as html. --%>
<script>
    function renderVolunteerNote(note, onResolved) {
        const item = document.createElement("li");
        item.className = "border rounded p-2 " + (note.open ? "border-orange-300 bg-orange-50" : "border-gray-200");
        const header = document.createElement("p");
        header.className = "text-xs text-gray-500";
        header.textContent = (note.alert ? (note.open ? "⚠️ Alert" : "✓ Alert handled") : "💬 Comment")
            + " · " + note.child + " · " + note.author + " · " + note.date + " · " + note.event;
        const text = document.createElement("p");
        text.className = "whitespace-pre-line text-gray-800";
        text.textContent = note.text;
        item.append(header, text);
        if (note.open) {
            const resolve = document.createElement("button");
            resolve.type = "button";
            resolve.className = "mt-1 text-xs bg-green-600 text-white px-2 py-0.5 rounded hover:bg-green-700";
            resolve.textContent = "Mark as handled";
            resolve.addEventListener("click", async () => {
                resolve.disabled = true;
                const response = await fetch("/admin/notes/" + note.id + "/resolve", { method: "POST" });
                if (response.ok) {
                    item.replaceWith(renderVolunteerNote(await response.json(), onResolved));
                    onResolved();
                } else {
                    resolve.disabled = false;
                }
            });
            item.append(resolve);
        }
        return item;
    }
</script>
