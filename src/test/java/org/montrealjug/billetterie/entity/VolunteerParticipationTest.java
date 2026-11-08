// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VolunteerParticipationTest {

    @Test
    void setFeedback_should_keep_the_rating_and_the_cleaned_comment() {
        var participation = new VolunteerParticipation();

        participation.setFeedback(5, "  Great day  ");

        assertThat(participation.hasFeedback()).isTrue();
        assertThat(participation.getFeedbackRating()).isEqualTo(5);
        assertThat(participation.getFeedbackComment()).isEqualTo("Great day");
        assertThat(participation.getFeedbackTime()).isNotNull();
    }

    @Test
    void setFeedback_should_store_no_blank_comment() {
        var participation = new VolunteerParticipation();

        participation.setFeedback(3, "   ");

        assertThat(participation.getFeedbackComment()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 6, -1 })
    void setFeedback_should_refuse_a_rating_out_of_1_to_5(int rating) {
        assertThatThrownBy(() -> new VolunteerParticipation().setFeedback(rating, null)).isInstanceOf(
            IllegalArgumentException.class
        );
    }

    @Test
    void setFeedback_should_refuse_a_too_long_comment() {
        var comment = "x".repeat(VolunteerParticipation.MAX_FEEDBACK_LENGTH + 1);

        assertThatThrownBy(() -> new VolunteerParticipation().setFeedback(4, comment)).isInstanceOf(
            IllegalArgumentException.class
        );
    }

    @Test
    void the_workshop_of_the_event_wins_over_the_default_one() {
        var volunteer = new Volunteer();
        volunteer.setDefaultWorkshopType(WorkshopType.LEGO_SPIKE);
        var participation = new VolunteerParticipation();
        participation.setVolunteer(volunteer);

        assertThat(participation.getEffectiveWorkshopType()).isEqualTo(WorkshopType.LEGO_SPIKE);
        participation.setWorkshopType(WorkshopType.VIDEO_GAMES);
        assertThat(participation.getEffectiveWorkshopType()).isEqualTo(WorkshopType.VIDEO_GAMES);
    }
}
