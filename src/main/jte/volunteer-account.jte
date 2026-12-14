@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.entity.Volunteer

@param Volunteer volunteer = null
@param String error = null

@template.layouts.guest_layout(title = I18n.t("account.title"), content = @`
<div class="overflow-y-auto h-full">
<div class="w-full max-w-md mx-auto bg-white md:rounded md:shadow-md p-4 md:p-8 my-0 md:my-4">
    @if(volunteer == null)
        <h1 class="text-2xl font-bold">${I18n.t("account.expired")}</h1>
        <p class="mt-3 text-gray-700">
            ${I18n.t("account.expiredText")}
        </p>
    @else
        <h1 class="text-2xl font-bold">${I18n.t("volunteer.hello", volunteer.getFirstName())}</h1>
        <p class="text-gray-600">${I18n.t("account.create")}</p>

        @if(error != null)
            <p class="mt-4 bg-red-100 text-red-700 px-3 py-2 rounded text-sm" role="alert">${error}</p>
        @endif

        <form method="POST" class="mt-6 space-y-4">
            <div>
                <label for="username" class="block text-sm text-gray-700 mb-1">${I18n.t("account.username")}</label>
                <input type="email" id="username" name="username" value="${volunteer.getEmail()}" readonly
                       autocomplete="username"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md bg-gray-100 text-gray-700">
            </div>
            <div>
                <label for="password" class="block text-sm text-gray-700 mb-1">${I18n.t("account.password")}</label>
                <input type="password" id="password" name="password" required minlength="8" maxlength="72"
                       autocomplete="new-password"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
                <p class="text-xs text-gray-500 mt-1">
                    ${I18n.t("account.passwordHint")}
                </p>
            </div>
            <div>
                <label for="confirmation" class="block text-sm text-gray-700 mb-1">Confirmation</label>
                <input type="password" id="confirmation" name="confirmation" required minlength="8" maxlength="72"
                       autocomplete="new-password"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
            </div>
            <button type="submit"
                    class="w-full text-white bg-d4k-orange px-3 py-2 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-600">
                ${I18n.t("account.submit")}
            </button>
        </form>
    @endif
</div>
</div>
`)
