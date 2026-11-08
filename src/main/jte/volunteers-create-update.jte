@import org.montrealjug.billetterie.entity.WorkshopType

@param org.montrealjug.billetterie.entity.Volunteer volunteer = null
@param String errorMessage = null

!{var isUpdate = volunteer != null && volunteer.getId() != null; }

@template.layouts.admin_layout(
title = (isUpdate ? "Update" : "Add") + " Volunteer",
content = @`

<div class="flex flex-col items-center justify-center">
    <div class="bg-white p-4 md:p-8 md:rounded md:shadow-md w-full max-w-md">
        @if(errorMessage != null)
            <p class="mb-4 bg-red-100 border border-red-400 text-red-700 px-4 py-2 rounded">${errorMessage}</p>
        @endif
        <form action="${"/admin/volunteers" + (isUpdate ? "/" + volunteer.getId() : "")}" method="POST" class="space-y-4">
            <div>
                <label for="firstName" class="block text-gray-700 font-medium mb-2">First name</label>
                <input type="text" id="firstName" name="firstName" required
                       value="${volunteer != null ? volunteer.getFirstName() : ""}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <div>
                <label for="lastName" class="block text-gray-700 font-medium mb-2">Last name</label>
                <input type="text" id="lastName" name="lastName" required
                       value="${volunteer != null ? volunteer.getLastName() : ""}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
            </div>
            <div>
                <label for="email" class="block text-gray-700 font-medium mb-2">Email</label>
                <input type="email" id="email" name="email"
                       value="${volunteer != null && volunteer.getEmail() != null ? volunteer.getEmail() : ""}"
                       class="w-full px-4 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                <p class="text-xs text-gray-500 mt-1">
                    Optional, but needed to email the volunteer and for their personal link.@if(isUpdate) Changing it changes the personal link.@endif
                </p>
            </div>
            <div>
                <label for="defaultWorkshopType" class="block text-gray-700 font-medium mb-2">Default workshop</label>
                <select id="defaultWorkshopType" name="defaultWorkshopType"
                        class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                    <option value="" selected="${volunteer == null || volunteer.getDefaultWorkshopType() == null}">None</option>
                    @for(WorkshopType type : WorkshopType.values())
                        <option value="${type.name()}" selected="${volunteer != null && volunteer.getDefaultWorkshopType() == type}">${type.label()}</option>
                    @endfor
                </select>
            </div>
            <%-- sign in to the volunteer space (event of the day, comments, feedback) --%>
            <fieldset class="border border-gray-200 rounded-md p-3 space-y-3">
                <legend class="px-1 text-gray-700 font-medium">Volunteer space sign in</legend>
                <div>
                    <label for="username" class="block text-sm text-gray-700 mb-1">Username</label>
                    <input type="text" id="username" name="username" autocomplete="off"
                           value="${volunteer != null && volunteer.getUsername() != null ? volunteer.getUsername() : ""}"
                           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                    <p class="text-xs text-gray-500 mt-1">Empty: the volunteer can't sign in.</p>
                </div>
                <div>
                    <label for="password" class="block text-sm text-gray-700 mb-1">Password</label>
                    <div class="flex gap-2">
                        <input type="password" id="password" name="password" autocomplete="new-password" minlength="8"
                               placeholder="${volunteer != null && volunteer.getPasswordHash() != null ? "Unchanged" : "8 characters minimum"}"
                               class="flex-1 min-w-0 px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
                        <button type="button" onclick="const p = document.getElementById('password'); p.type = p.type === 'password' ? 'text' : 'password';"
                                class="shrink-0 px-3 py-2 text-sm border border-gray-300 rounded-md hover:bg-gray-50">Show</button>
                    </div>
                    <p class="text-xs text-gray-500 mt-1">Give it to the volunteer; it is never stored in clear and can't be read back.</p>
                </div>
            </fieldset>
            @template.layouts.diet_fields(volunteer = volunteer)
            <div class="flex justify-center gap-2">
                <button type="submit"
                        class="bg-blue-500 text-white font-medium px-4 py-2 rounded-md hover:bg-blue-600 focus:outline-none focus:ring focus:ring-blue-300">
                    ${isUpdate ? "Update" : "Add"} volunteer
                </button>
                <a href="/admin/volunteers"
                   class="bg-red-500 text-white font-medium px-4 py-2 rounded-md hover:bg-red-600 focus:outline-none focus:ring focus:ring-red-300">Cancel</a>
            </div>
        </form>
    </div>
</div>
`)
