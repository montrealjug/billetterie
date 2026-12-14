@import org.montrealjug.billetterie.entity.Volunteer
@import org.montrealjug.billetterie.entity.Volunteer.Allergy
@import org.montrealjug.billetterie.entity.Volunteer.Diet

@param Volunteer volunteer

<%-- compact dietary needs of a volunteer (nothing when there is none) --%>
@if(volunteer.getDiet() != Diet.NONE)
    <span class="px-1.5 rounded bg-green-50 text-green-800 border border-green-200">${volunteer.getDiet() == Diet.VEGAN ? "vegan" : "vegetarian"}</span>
@endif
@for(Allergy allergy : volunteer.getAllergies())
    <span class="px-1.5 rounded bg-orange-50 text-orange-800 border border-orange-200" title="Allergy">⚠ ${allergy.label()}</span>
@endfor
@if(volunteer.getDietNotes() != null && !volunteer.getDietNotes().isBlank())
    <span class="px-1.5 rounded bg-gray-50 text-gray-700 border border-gray-200" title="Notes">${volunteer.getDietNotes()}</span>
@endif
