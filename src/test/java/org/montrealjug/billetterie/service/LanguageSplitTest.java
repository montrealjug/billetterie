// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.Event;

// the old « Français / English » texts split into the French and English columns
class LanguageSplitTest {

    @Test
    void a_workshop_with_a_bilingual_title_and_a_french_then_english_description_is_split_for_sure() {
        var activity = new Activity();
        activity.setLanguagesSplit(false);
        activity.setTitle(
            "Atelier robotique - 8 à 10 ans (après midi / PM) / Robotics Workshop - Ages 8 to 10 (afternoon)"
        );
        activity.setDescription(
            "Programmer un robot avec Scratch est très amusant. Votre enfant travaillera en binôme.\r\n\r\n" +
                "Programming a robot with Scratch is very entertaining. Your child will work in pairs."
        );

        LanguageSplit.split(activity);

        assertThat(activity.getTitle()).isEqualTo("Atelier robotique - 8 à 10 ans (après midi / PM)");
        assertThat(activity.getTitleEn()).isEqualTo("Robotics Workshop - Ages 8 to 10 (afternoon)");
        assertThat(activity.getDescription()).startsWith("Programmer un robot").doesNotContain("Programming");
        assertThat(activity.getDescriptionEn()).startsWith("Programming a robot");
        assertThat(activity.isTranslationToCheck()).isFalse();
        assertThat(activity.isLanguagesSplit()).isTrue();
        // the emails stay in both languages
        assertThat(activity.getBilingualTitle()).isEqualTo(
            "Atelier robotique - 8 à 10 ans (après midi / PM) / Robotics Workshop - Ages 8 to 10 (afternoon)"
        );
        assertThat(activity.title(true)).isEqualTo("Robotics Workshop - Ages 8 to 10 (afternoon)");
    }

    @Test
    void an_event_description_is_split_at_its_english_line() {
        var event = new Event();
        event.setTitle("Atelier Devoxx4Kids - Novembre");
        event.setDescription(
            "Des **ateliers** pour les enfants.\n\n&nbsp;\n\n*[English] English version*\n\n**Workshops** for children."
        );

        LanguageSplit.split(event);

        assertThat(event.getDescription()).startsWith("Des **ateliers**").doesNotContain("English");
        assertThat(event.getDescriptionEn()).isEqualTo("**Workshops** for children.");
        // no English title: kept in French, to check
        assertThat(event.getTitle()).isEqualTo("Atelier Devoxx4Kids - Novembre");
        assertThat(event.getTitleEn()).isNull();
        assertThat(event.title(true)).isEqualTo("Atelier Devoxx4Kids - Novembre");
        assertThat(event.isTranslationToCheck()).isTrue();
    }

    @Test
    void a_description_in_french_only_stays_in_french_to_check() {
        var description = LanguageSplit.description("Des robots et des jeux.\n\nLes enfants programment en équipe.");

        assertThat(description.french()).isEqualTo("Des robots et des jeux.\n\nLes enfants programment en équipe.");
        assertThat(description.english()).isNull();
        assertThat(description.sure()).isFalse();
    }

    @Test
    void the_text_on_the_line_of_a_language_marker_is_kept() {
        var event = new Event();
        event.setTitle("Atelier spécial / Special workshop");
        event.setDescription(
            "[Français] Bienvenue à tous les enfants\nLes ateliers durent une demi-journée.\n\n" +
                "[English] Welcome to all the kids\nThe workshops last half a day."
        );

        LanguageSplit.split(event);

        assertThat(event.getDescription()).isEqualTo(
            "Bienvenue à tous les enfants\nLes ateliers durent une demi-journée."
        );
        assertThat(event.getDescriptionEn()).isEqualTo("Welcome to all the kids\nThe workshops last half a day.");
    }

    @Test
    void a_french_description_ending_with_a_date_is_not_split() {
        var description = LanguageSplit.description(
            "Venez programmer avec nous, petits et grands.\n\nDate : 14 juin, de 9h à 16h"
        );

        assertThat(description.english()).isNull();
        assertThat(description.french()).endsWith("de 9h à 16h");
        assertThat(description.sure()).isFalse();
    }

    @Test
    void the_texts_before_the_split_are_kept_once() {
        var activity = new Activity();
        activity.setLanguagesSplit(false);
        activity.setTitle("Atelier Scratch / Python");
        activity.setDescription("Un robot.\n\nA robot with the kids.");

        LanguageSplit.split(activity);
        activity.setTitle("Atelier Scratch et Python");
        LanguageSplit.split(activity);

        assertThat(activity.getOriginalTitle()).isEqualTo("Atelier Scratch / Python");
        assertThat(activity.getOriginalDescription()).isEqualTo("Un robot.\n\nA robot with the kids.");
    }
}
