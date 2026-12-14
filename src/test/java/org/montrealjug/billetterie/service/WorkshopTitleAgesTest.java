// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// the ages of the titles move to the configuration of the workshops
class WorkshopTitleAgesTest {

    @Test
    void the_ages_leave_the_french_and_english_titles() {
        assertThat(
            WorkshopTitleAges.clean("Atelier robotique avec Scratch et les mBots - 8 à 10 ans (matin)")
        ).isEqualTo(new WorkshopTitleAges.Cleaned("Atelier robotique avec Scratch et les mBots (matin)", 8, 10));
        assertThat(WorkshopTitleAges.clean("Atelier Lego Spike Prime - 10 à 12 ans (après midi / PM)")).isEqualTo(
            new WorkshopTitleAges.Cleaned("Atelier Lego Spike Prime (après midi / PM)", 10, 12)
        );
        assertThat(
            WorkshopTitleAges.clean("Robotics Workshop with Scratch and mBots - Ages 8 to 10 (morning)")
        ).isEqualTo(new WorkshopTitleAges.Cleaned("Robotics Workshop with Scratch and mBots (morning)", 8, 10));
        assertThat(WorkshopTitleAges.clean("Workshop First Programmation - 5 to 7 yo")).isEqualTo(
            new WorkshopTitleAges.Cleaned("Workshop First Programmation", 5, 7)
        );
        assertThat(WorkshopTitleAges.clean("Jeux vidéo (12-14 ans)")).isEqualTo(
            new WorkshopTitleAges.Cleaned("Jeux vidéo", 12, 14)
        );
    }

    @Test
    void a_title_without_ages_stays_as_it_is() {
        assertThat(WorkshopTitleAges.clean("Atelier robotique (matin)")).isEqualTo(
            new WorkshopTitleAges.Cleaned("Atelier robotique (matin)", null, null)
        );
        assertThat(WorkshopTitleAges.clean(null)).isEqualTo(new WorkshopTitleAges.Cleaned(null, null, null));
    }
}
