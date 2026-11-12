@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.ui.PresentationEvent
@import org.montrealjug.billetterie.ui.PresentationActivity
@import org.montrealjug.billetterie.ui.Utils

@param PresentationEvent event = null
@param String error = null

@template.layouts.guest_layout(
title = "Event List",
content = @`
<div class="flex flex-col items-center justify-center-safe h-full w-full bg-gray-100 py-2 md:p-2 lg:p-4">
    @if(error != null)
        <div id="main-error-message" class="bg-red-500 text-white p-4 mb-4 rounded-md w-full max-w-4xl">
            ${error}
        </div>
    @endif
    @if(event != null)
    <%-- morning (before noon) and afternoon workshops are shown apart: parents used to mix them up --%>
    !{var sortedActivities = event.activities().stream().sorted(java.util.Comparator.comparing(PresentationActivity::time)).toList(); }
    !{var morning = sortedActivities.stream().filter(a -> a.time().isBefore(java.time.LocalTime.NOON)).toList(); }
    !{var afternoon = sortedActivities.stream().filter(a -> !a.time().isBefore(java.time.LocalTime.NOON)).toList(); }
    <div class="w-full max-w-full h-full md:rounded md:h-auto md:max-h-full md:p-4 lg:p-8 lg:max-w-6xl flex flex-col justify-end-safe md:bg-white md:shadow-md">
        <div class="p-2 grow-1 w-full max-w-full md:p-0 overflow-y-auto flex flex-col gap-4">
            <%-- event header --%>
            <div class="flex flex-col md:flex-row items-start gap-4 bg-white rounded-lg p-4 shadow-sm md:shadow-none md:p-0">
                <div class="grow-1">
                    <h2 class="text-2xl font-bold text-gray-900">${event.title()}</h2>
                    <p class="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-gray-700">
                        <span>📅 <strong>${Utils.DATE_FORMAT.format(event.date())}</strong></span>
                        @if(event.location() != null && !event.location().isBlank())
                            <span>📍 ${event.location()}</span>
                        @endif
                    </p>
                </div>
            </div>

            @template.layouts.event_description(description = event.description())

            <%-- workshops, morning then afternoon --%>
            @template.layouts.activity_section(icon = "☀️", label = I18n.t("period.morning"), activities = morning,
                sectionClass = "bg-amber-50 border-amber-300", badgeClass = "bg-amber-100 text-amber-900")
            @template.layouts.activity_section(icon = "🌇", label = I18n.t("period.afternoon"), activities = afternoon,
                sectionClass = "bg-indigo-50 border-indigo-300", badgeClass = "bg-indigo-100 text-indigo-900")
        </div>
        <div class="flex justify-end pt-2 pr-2 md:pr-0 md:pt-4 lg:pt-8">
            <button id="register-button" onclick="displayRegistrationModal()"
                    class="bg-d4k-orange text-white px-3 py-2 rounded border hover:opacity-80 focus:outline-none focus:ring focus:ring-orange-300">
                ${I18n.t("home.register")}
            </button>
        </div>
        <div id="success-registration-message" class="md:mt-4 p-4 bg-green-100 text-green-700 rounded-md hidden">
            ${I18n.t("home.registered")}
        </div>
        <div id="success-returning-message" class="md:mt-4 p-4 bg-green-100 text-green-700 rounded-md hidden">
            ${I18n.t("home.returning")}
        </div>
    </div>
    @else
    <div class="bg-white p-8 rounded shadow-md w-full max-w-4xl">
        ${I18n.t("home.noEvent")}
    </div>
    @endif
</div>
<script>
    // the texts of the registration popup, in the language of the page (the html of the popup is built below)
    const T = {
        register: "${I18n.t("home.register")}",
        firstTime: "${I18n.t("home.firstTime")}",
        email: "${I18n.t("form.email")}",
        firstName: "${I18n.t("form.firstName")}",
        lastName: "${I18n.t("form.lastName")}",
        confirmEmail: "${I18n.t("form.confirmEmail")}",
        cancel: "${I18n.t("form.cancel")}",
        submit: "${I18n.t("form.submit")}",
        noEmail: "${I18n.t("home.noEmail")}",
        allFields: "${I18n.t("form.allFields")}",
        emailsDiffer: "${I18n.t("home.emailsDiffer")}",
        failed: "${I18n.t("home.failed")}",
        error: "${I18n.t("form.error")}",
    };

    function displayRegistrationModal() {
        // Create the modal elements
        const modal = document.createElement("div");
        modal.id = "registration-modal";
        modal.className = "fixed inset-0 flex items-center justify-center bg-black/50 z-50";
        @raw
        modal.innerHTML = `
        <div class="bg-white rounded-lg shadow-md p-6 w-96">
            <h2 class="text-lg font-semibold text-gray-800 mb-4">${T.register}</h2>
            <p id="first-registration-message" class="text-gray-800 text-sm mb-4 hidden">
              ${T.firstTime}
            </p>
            <form id="registration-form" class="space-y-4">
                <fieldset>
                    <div>
                        <label for="email" class="block text-gray-700">${T.email}</label>
                        <input type="email" id="email" name="email" class="border border-gray-300 rounded px-3 py-2 w-full" required>
                    </div>
                </fieldset>
                <p id="error-message" class="text-red-500 text-sm hidden"></p>
                <div class="flex justify-end gap-2">
                    <button type="button" onclick="closeModal()" class="bg-gray-300 text-gray-700 px-3 py-1 rounded hover:bg-gray-400 focus:outline-none focus:ring">${T.cancel}</button>
                    <button type="submit" class="bg-d4k-orange text-white px-3 py-1 rounded hover:opacity-80 focus:outline-none focus:ring focus:ring-orange-300">${T.submit}</button>
                </div>
            </form>
        </div>
        `;
        @endraw
        // add the modal in DOM
        document.body.appendChild(modal);
        const form = modal.querySelector("#registration-form");
        form.addEventListener("submit", onRegistrationFormSubmit);
    }

    function closeModal() {
        const modal = document.getElementById("registration-modal");
        if (modal) {
            modal.remove();
        }
    }

    function displayFullRegistrationForm(form, email) {
        const fieldSet = form.querySelector("fieldset");
        @raw
        fieldSet.innerHTML = `
        <div>
            <label for="first-name" class="block text-gray-700">${T.firstName}</label>
            <input type="text" id="first-name" name="firstName" class="border border-gray-300 rounded px-3 py-2 w-full" required>
        </div>
        <div>
            <label for="last-name" class="block text-gray-700">${T.lastName}</label>
            <input type="text" id="last-name" name="lastName" class="border border-gray-300 rounded px-3 py-2 w-full" required>
        </div>
        <div>
            <label for="email" class="block text-gray-700">${T.email}</label>
            <input type="email" id="email" name="email" class="border border-gray-300 rounded px-3 py-2 w-full" required>
        </div>
        <div>
            <label for="confirm-email" class="block text-gray-700">${T.confirmEmail}</label>
            <input type="email" id="confirm-email" name="confirmEmail" class="border border-gray-300 rounded px-3 py-2 w-full" required>
        </div>
        `;
        @endraw
        form.email.value = email;
        form.parentElement.querySelector("#first-registration-message").classList.remove("hidden");
    }
    async function onRegistrationFormSubmit(event) {
        event.preventDefault();
        const form = event.target;
        const errorMessage = form.querySelector("#error-message");
        errorMessage.classList.add("hidden");
        const isFullRegistration = form.querySelector("#confirm-email") !== null;
        if (isFullRegistration) {
            await registerNewBooker(form, errorMessage);
        } else {
            await checkReturningBooker(form, errorMessage);
        }
    }

    async function checkReturningBooker(form, errorMessage) {
        const email = form.email.value.trim();
        if (!email) {
            errorMessage.textContent = T.noEmail;
            errorMessage.classList.remove("hidden");
            return;
        }
        try {
            const response = await fetch("/check-returning-booker", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                },
                body: JSON.stringify({ email }),
            });
            switch (response.status) {
                case 204:
                    onRegistrationCompleted("returning");
                    break;
                case 404:
                    displayFullRegistrationForm(form, email);
                    break;
                default:
                    console.error("unexpected status code: " + response.status);
                    errorMessage.textContent = T.error;
                    errorMessage.classList.remove("hidden");
                    break;
            }
        } catch (error) {
            console.error("Error during registration:", error);
            errorMessage.textContent = T.error;
            errorMessage.classList.remove("hidden");
        }
    }

    async function registerNewBooker(form, errorMessage) {
        // Gather form data
        const firstName = form.firstName.value.trim();
        const lastName = form.lastName.value.trim();
        const email = form.email.value.trim();
        const confirmEmail = form.confirmEmail.value.trim();
        // Validate inputs
        if (!firstName || !lastName || !email || !confirmEmail) {
            errorMessage.textContent = T.allFields;
            errorMessage.classList.remove("hidden");
            return;
        }
        if (email !== confirmEmail) {
            errorMessage.textContent = T.emailsDiffer;
            errorMessage.classList.remove("hidden");
            return;
        }
        // Send HTTP POST request
        try {
            const response = await fetch("/register-booker", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                },
                body: JSON.stringify({ firstName, lastName, email }),
            });
            if (response.ok) {
                onRegistrationCompleted("registration");
            } else {
                const errorData = await response.json();
                errorMessage.textContent = errorData.message || T.failed;
                errorMessage.classList.remove("hidden");
            }
        } catch (error) {
            console.error("Error during registration:", error);
            errorMessage.textContent = T.error;
            errorMessage.classList.remove("hidden");
        }
    }

    function onRegistrationCompleted(registrationType) {
        closeModal();
        @raw
        const successMessageId = `success-${registrationType}-message`;
        @endraw
        // Show success message
        const successMessage = document.getElementById(successMessageId);
        successMessage.classList.remove("hidden");
        // Disable register button
        const registerButton = document.getElementById("register-button");
        registerButton.disabled = true;
        registerButton.classList.add("hidden", "md:inline", "md:opacity-50", "md:cursor-not-allowed");
    }
</script>
`)
