@param boolean error = false
@param boolean locked = false
@param boolean created = false

@template.layouts.guest_layout(title = "Admin Login", content = @`
  <div class="flex items-center justify-center">
    <form class="max-w-md w-full rounded bg-white p-8 shadow-md space-y-8" action="/admin/login" method="POST">
      <fieldset class="space-y-8 bg-gray-100 p-4 rounded-md shadow">
        <h1 class="text-center text-2xl md:text-3xl font-bold">Connexion / Sign in</h1>
        <p class="text-center text-sm text-gray-600">Admins et bénévoles / Admins and volunteers</p>
        @if(error)
            <p class="text-center text-sm bg-red-100 text-red-700 px-3 py-2 rounded" role="alert">
                Identifiant ou mot de passe incorrect. / Wrong username or password.
            </p>
        @endif
        @if(created)
            <p class="text-center text-sm bg-green-100 text-green-800 px-3 py-2 rounded" role="status">
                Compte créé : connectez-vous avec votre adresse courriel. / Account created: sign in with your email address.
            </p>
        @endif
        @if(locked)
            <p class="text-center text-sm bg-red-100 text-red-700 px-3 py-2 rounded" role="alert">
                Trop d'essais : réessayez dans 15 minutes. / Too many attempts: try again in 15 minutes.
            </p>
        @endif
        <label for="username" class="hidden">Username:</label>
        <input type="text"
               name="username"
               required
               id="username"
               autocomplete="username"
               autocapitalize="none"
               maxlength="100"
               class="rounded-md w-full px-3 py-2 border border-gray-400 bg-white"
               placeholder="Username">
        <label for="password" class="hidden">Password:</label>
        <input type="password"
               name="password"
               required
               id="password"
               autocomplete="current-password"
               class="rounded-md w-full px-3 py-2 border border-gray-400 bg-white"
               placeholder="Password">
      </fieldset>
      <div class="flex justify-between">
        <button type="submit"
                class="w-36 text-white bg-d4k-orange px-3 py-2 rounded hover:bg-orange-600 focus:outline-none focus:ring focus:ring-orange-600">
          Login
        </button>
        <button type="button"
                onclick="window.location.href = '/';"
                class="w-36 text-white bg-red-500 hover:bg-red-600 px-3 py-2 rounded focus:outline-none focus:ring focus:ring-red-300">
          Cancel
        </button>
      </div>
    </form>
  </div>
  @template.layouts.csrf_script()
`)
