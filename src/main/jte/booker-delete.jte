@import org.montrealjug.billetterie.ui.I18n
@param String state
@param String signature
@param String email = null

@template.layouts.guest_layout(title = I18n.t("delete.title"), content = @`
  <div class="flex items-center justify-center">
    <div class="max-w-md w-full rounded bg-white p-8 shadow-md space-y-6">
      <h1 class="text-center text-2xl font-bold">${I18n.t("delete.title")}</h1>
      @if(state.equals("CONFIRM"))
        <p>${I18n.html("delete.confirm", email)}</p>
        <form action="/bookings/${signature}/delete" method="POST" class="flex justify-between">
          <button type="submit"
                  class="text-white bg-red-500 hover:bg-red-600 px-3 py-2 rounded focus:outline-none focus:ring focus:ring-red-300">
            ${I18n.t("delete.delete")}
          </button>
          <a href="/"
             class="text-gray-700 bg-gray-300 hover:bg-gray-400 px-3 py-2 rounded focus:outline-none focus:ring">
            ${I18n.t("form.cancel")}
          </a>
        </form>
      @elseif(state.equals("DELETED"))
        <p>${I18n.html("delete.deleted", email)}</p>
        <p class="text-center"><a href="/" class="text-d4k-orange underline">Devoxx4Kids Québec</a></p>
      @elseif(state.equals("HAS_REGISTRATIONS"))
        <p>${I18n.html("delete.hasRegistrations", email, "/bookings/" + signature)}</p>
      @else
        <p>${I18n.t("delete.unknown")}</p>
        <p class="text-center"><a href="/" class="text-d4k-orange underline">Devoxx4Kids Québec</a></p>
      @endif
    </div>
  </div>
`)
