// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class WorkshopTypeTest {

    // the real titles of the workshops
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Atelier première programmation - 5 à 7 ans (matin) / First Programming Workshop - Ages 5 to 7 | FIRST_PROGRAMMING | 3",
            "Atelier robotique avec Scratch et les mBots - 8 à 10 ans (après midi / PM) | ROBOTICS | 3",
            "Atelier Lego Spike Prime - 10 à 12 ans (matin) / Lego Spike Prime Workshop | LEGO_SPIKE | 2",
            "Atelier Programmation de jeux vidéo - 12 à 14 ans (matin) / Video Game Programming Workshop | VIDEO_GAMES | 2",
        }
    )
    void fromTitle_should_recognize_the_workshop_and_its_minimum_of_volunteers(
        String title,
        WorkshopType expectedType,
        int expectedMinimum
    ) {
        var activity = new Activity();
        activity.setTitle(title);

        assertThat(activity.getEffectiveWorkshopType()).contains(expectedType);
        assertThat(activity.getEffectiveMinVolunteers()).isEqualTo(expectedMinimum);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "Atelier surprise")
    void unknown_titles_have_no_type_and_no_minimum(String title) {
        var activity = new Activity();
        activity.setTitle(title);

        assertThat(activity.getEffectiveWorkshopType()).isEmpty();
        assertThat(activity.getEffectiveMinVolunteers()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 5 })
    void the_chosen_type_and_minimum_win_over_the_title(int minimum) {
        var activity = new Activity();
        activity.setTitle("Atelier Lego Spike Prime");
        activity.setWorkshopType(WorkshopType.ROBOTICS);
        activity.setMinVolunteers(minimum);

        assertThat(activity.getEffectiveWorkshopType()).contains(WorkshopType.ROBOTICS);
        assertThat(activity.getEffectiveMinVolunteers()).isEqualTo(minimum);
    }
}
