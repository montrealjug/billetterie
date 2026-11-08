@import org.montrealjug.billetterie.entity.Volunteer

@param Volunteer volunteer = null
@param String error = null

@template.layouts.guest_layout(title = "Compte bénévole / Volunteer account", content = @`
<div class="overflow-y-auto h-full">
<div class="w-full max-w-md mx-auto bg-white md:rounded md:shadow-md p-4 md:p-8 my-0 md:my-4">
    @if(volunteer == null)
        <h1 class="text-2xl font-bold">Lien expiré / Expired link</h1>
        <p class="mt-3 text-gray-700">
            Ce lien n'est plus valable (il sert une seule fois, pendant 7 jours). Demandez un nouveau lien à l'équipe Devoxx4Kids Québec.
        </p>
        <p class="mt-2 text-gray-700">
            This link is not valid anymore (it works once, for 7 days). Ask the Devoxx4Kids Québec team for a new one.
        </p>
    @else
        <h1 class="text-2xl font-bold">Bonjour ${volunteer.getFirstName()} !</h1>
        <p class="text-gray-600">Créez votre compte bénévole / Create your volunteer account</p>

        @if(error != null)
            <p class="mt-4 bg-red-100 text-red-700 px-3 py-2 rounded text-sm" role="alert">${error}</p>
        @endif

        <form method="POST" class="mt-6 space-y-4">
            <div>
                <label for="username" class="block text-sm text-gray-700 mb-1">Identifiant / Username</label>
                <input type="email" id="username" name="username" value="${volunteer.getEmail()}" readonly
                       autocomplete="username"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md bg-gray-100 text-gray-700">
            </div>
            <div>
                <label for="password" class="block text-sm text-gray-700 mb-1">Mot de passe / Password</label>
                <input type="password" id="password" name="password" required minlength="8" maxlength="72"
                       autocomplete="new-password"
                       class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-orange-300 focus:outline-none">
                <p class="text-xs text-gray-500 mt-1">
                    8 caractères minimum, pas un mot de passe courant. Une phrase facile à retenir est idéale.
                    / 8 characters minimum, not a common password. An easy to remember sentence is ideal.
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
                Créer mon compte / Create my account
            </button>
        </form>
    @endif
</div>
</div>
`)
