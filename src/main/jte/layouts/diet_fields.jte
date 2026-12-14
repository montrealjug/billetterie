@import org.montrealjug.billetterie.ui.I18n
@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.entity.Volunteer.Allergy
@import org.montrealjug.billetterie.entity.Volunteer.Diet

@param Volunteer volunteer = null

<%-- dietary needs of a volunteer: used in the admin form and on the volunteer page --%>
!{var currentDiet = volunteer != null ? volunteer.getDiet() : Diet.NONE; }
<fieldset>
    <legend class="block text-gray-700 font-medium mb-2">${I18n.t("diet.diet")}</legend>
    <div class="flex flex-wrap gap-2">
        @for(Diet diet : Diet.values())
            <label class="flex items-center gap-2 px-3 py-1.5 border border-gray-300 rounded-md cursor-pointer hover:bg-gray-50">
                <input type="radio" name="diet" value="${diet.name()}" checked="${diet == currentDiet}">
                <span class="text-sm">@template.layouts.bilingual_text(text = diet.label())</span>
            </label>
        @endfor
    </div>
</fieldset>
<fieldset>
    <legend class="block text-gray-700 font-medium mb-2">Allergies</legend>
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-1">
        @for(Allergy allergy : Allergy.values())
            <label class="flex items-center gap-2 text-sm cursor-pointer">
                <input type="checkbox" name="allergies" value="${allergy.name()}"
                       checked="${volunteer != null && volunteer.getAllergies().contains(allergy)}">
                <span>@template.layouts.bilingual_text(text = allergy.label())</span>
            </label>
        @endfor
    </div>
</fieldset>
<div>
    <label for="dietNotes" class="block text-gray-700 font-medium mb-2">${I18n.t("diet.notes")}</label>
    <input type="text" id="dietNotes" name="dietNotes" maxlength="255"
           value="${volunteer != null && volunteer.getDietNotes() != null ? volunteer.getDietNotes() : ""}"
           class="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring focus:ring-blue-300 focus:outline-none">
</div>
