// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import org.hibernate.annotations.ColumnDefault;

// a volunteer, shared by all events; reaches their personal page with a signed link (no password)
@Entity
public class Volunteer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;
    private String lastName;

    // optional (a CSV import only has names): no email, no message and no personal link
    @Column(unique = true)
    private String email;

    @Column(unique = true)
    private String emailSignature;

    // to sign in the volunteer space (Events of the day, comments, feedback); no username: can't sign in
    @Column(unique = true)
    private String username;

    // BCrypt hash, never the password
    private String passwordHash;

    // the invitation to create their account (see `VolunteerAccountService`): SHA-256 of the emailed token
    // (the token itself is never stored), and until when it can be used
    private String accountTokenHash;
    private Instant accountTokenExpiry;

    // where the volunteer helps by default; the workshop of each event can be changed by an admin
    @Enumerated(EnumType.STRING)
    private WorkshopType defaultWorkshopType;

    @Column(nullable = false, updatable = false)
    private Instant creationTime = Instant.now();

    // before the roles: a « moderator » checked the children in; became the role CHECKIN (see `VolunteerService`)
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean moderator;

    // dietary needs, for every event
    @Enumerated(EnumType.STRING)
    private Diet diet = Diet.NONE;

    @ElementCollection(fetch = FetchType.EAGER)
    @Enumerated(EnumType.STRING)
    @CollectionTable(name = "volunteer_allergy")
    @Column(name = "allergy")
    private Set<Allergy> allergies = new TreeSet<>();

    // other allergies or dietary notes, free text
    private String dietNotes;

    public enum Diet {
        NONE("Aucun / None"),
        VEGETARIAN("Végétarien / Vegetarian"),
        VEGAN("Végan / Vegan");

        private final String label;

        Diet(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    // the priority food allergens in Canada
    public enum Allergy {
        PEANUTS("Arachides / Peanuts"),
        TREE_NUTS("Noix / Tree nuts"),
        MILK("Lait / Milk"),
        EGGS("Œufs / Eggs"),
        FISH("Poisson / Fish"),
        SHELLFISH("Crustacés et mollusques / Shellfish"),
        SESAME("Sésame / Sesame"),
        SOY("Soja / Soy"),
        GLUTEN("Gluten / Wheat"),
        MUSTARD("Moutarde / Mustard"),
        SULPHITES("Sulfites / Sulphites");

        private final String label;

        Allergy(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public Diet getDiet() {
        return diet == null ? Diet.NONE : diet;
    }

    public void setDiet(Diet diet) {
        this.diet = diet == null ? Diet.NONE : diet;
    }

    public Set<Allergy> getAllergies() {
        return allergies;
    }

    public void setAllergies(Set<Allergy> allergies) {
        this.allergies.clear();
        if (allergies != null) {
            this.allergies.addAll(allergies);
        }
    }

    public String getDietNotes() {
        return dietNotes;
    }

    public void setDietNotes(String dietNotes) {
        this.dietNotes = dietNotes;
    }

    // anything the kitchen must know about
    public boolean hasDietaryNeeds() {
        return getDiet() != Diet.NONE || !allergies.isEmpty() || (dietNotes != null && !dietNotes.isBlank());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getEmailSignature() {
        return emailSignature;
    }

    public void setEmailSignature(String emailSignature) {
        this.emailSignature = emailSignature;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public WorkshopType getDefaultWorkshopType() {
        return defaultWorkshopType;
    }

    public void setDefaultWorkshopType(WorkshopType defaultWorkshopType) {
        this.defaultWorkshopType = defaultWorkshopType;
    }

    public boolean hasEmail() {
        return email != null && !email.isBlank();
    }

    public boolean canSignIn() {
        return username != null && passwordHash != null;
    }

    public String getAccountTokenHash() {
        return accountTokenHash;
    }

    public void setAccountTokenHash(String accountTokenHash) {
        this.accountTokenHash = accountTokenHash;
    }

    public Instant getAccountTokenExpiry() {
        return accountTokenExpiry;
    }

    public void setAccountTokenExpiry(Instant accountTokenExpiry) {
        this.accountTokenExpiry = accountTokenExpiry;
    }

    public String getFullName() {
        return (Objects.requireNonNullElse(firstName, "") + " " + Objects.requireNonNullElse(lastName, "")).strip();
    }

    // what the volunteer can do (see `VolunteerRole`); the default in the column: a plain volunteer
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'VOLUNTEER'")
    @Column(nullable = false)
    private VolunteerRole role = VolunteerRole.VOLUNTEER;

    public VolunteerRole getRole() {
        return role == null ? VolunteerRole.VOLUNTEER : role;
    }

    public void setRole(VolunteerRole role) {
        this.role = role == null ? VolunteerRole.VOLUNTEER : role;
    }

    public boolean isModerator() {
        return moderator;
    }

    public void setModerator(boolean moderator) {
        this.moderator = moderator;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    public void setCreationTime(Instant creationTime) {
        this.creationTime = creationTime;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Volunteer volunteer = (Volunteer) o;
        return Objects.equals(id, volunteer.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
