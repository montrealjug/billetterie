// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;
import org.montrealjug.billetterie.entity.ActivityParticipantKey;

public class UtilsTest {

    @Test
    void bilingual_should_split_a_title_at_the_slash_outside_parentheses() {
        org.assertj.core.api.Assertions.assertThat(
            Utils.bilingual("Atelier Lego - 10 à 12 ans (après midi / PM) / Lego Workshop - Ages 10 to 12")
        ).containsExactly("Atelier Lego - 10 à 12 ans (après midi / PM)", "Lego Workshop - Ages 10 to 12");
        org.assertj.core.api.Assertions.assertThat(
            Utils.bilingual("Atelier (matin) / Workshop (morning)")
        ).containsExactly("Atelier (matin)", "Workshop (morning)");
        // no English part: the title as it is
        org.assertj.core.api.Assertions.assertThat(Utils.bilingual("Atelier Scratch (8 / 10 ans)")).isNull();
        org.assertj.core.api.Assertions.assertThat(Utils.bilingual("Atelier Scratch")).isNull();
        org.assertj.core.api.Assertions.assertThat(Utils.bilingual(null)).isNull();
    }

    @Test
    void the_descriptions_are_split_in_french_and_english() {
        org.assertj.core.api.Assertions.assertThat(
            Utils.bilingualEventDescription(
                "*[Francais] Version française*<br />\nBonjour\n\n*[English] English version*<br />\nHello"
            )
        ).containsExactly("Bonjour", "Hello");
        org.assertj.core.api.Assertions.assertThat(Utils.bilingualEventDescription("Bonjour seulement")).isNull();
        org.assertj.core.api.Assertions.assertThat(Utils.eventDescription("Bonjour", "")).isEqualTo("Bonjour");
        org.assertj.core.api.Assertions.assertThat(
            Utils.bilingualEventDescription(Utils.eventDescription("Bonjour", "Hello"))
        ).containsExactly("Bonjour", "Hello");
        org.assertj.core.api.Assertions.assertThat(
            Utils.bilingualDescription("Des robots\n\n[English]\n\nRobots")
        ).containsExactly("Des robots", "Robots");
        org.assertj.core.api.Assertions.assertThat(Utils.activityDescriptionToHtml("Sans anglais")).doesNotContain(
            "data-lang"
        );
    }

    @Test
    void toPresentationActivities_should_count_participants_and_waiting_participants() {
        // Arrange
        Activity activity = new Activity();
        activity.setId(1L);
        activity.setTitle("Test Activity");
        activity.setDescription("Test Description");
        activity.setMaxParticipants(10);
        activity.setMaxWaitingQueue(5);
        activity.setStartTime(LocalDateTime.now());

        Set<ActivityParticipant> participants = new HashSet<>();

        // Add 10 regular participants
        for (int i = 0; i < 10; i++) {
            ActivityParticipant ap = new ActivityParticipant();
            ap.setActivity(activity);

            // Set a unique participant ID for each participant
            ActivityParticipantKey key = new ActivityParticipantKey();
            key.setActivityId(activity.getId());
            key.setParticipantId(i + 1); // Unique ID for each participant
            ap.setActivityParticipantKey(key);

            participants.add(ap);
        }

        // Add 2 waiting participants
        for (int i = 0; i < 2; i++) {
            ActivityParticipant ap = new ActivityParticipant();
            ap.setActivity(activity);

            // Set a unique participant ID for each participant
            ActivityParticipantKey key = new ActivityParticipantKey();
            key.setActivityId(activity.getId());
            key.setParticipantId(i + 100); // Unique ID for each waiting participant
            ap.setActivityParticipantKey(key);

            participants.add(ap);
        }

        activity.setParticipants(participants);

        Set<Activity> activities = new HashSet<>();
        activities.add(activity);

        // Act
        var result = Utils.toPresentationActivities(activities);

        // Assert
        assertThat(result).hasSize(1);
        var presentationActivity = result.getFirst();
        assertThat(presentationActivity.id()).isEqualTo(1L);
        assertThat(presentationActivity.title()).isEqualTo("Test Activity");
        assertThat(presentationActivity.description()).isEqualTo("<p>Test Description</p>\n");
        assertThat(presentationActivity.maxParticipants()).isEqualTo(10);
        assertThat(presentationActivity.maxWaitingQueue()).isEqualTo(5);
        assertThat(presentationActivity.participants().size()).isEqualTo(10);
        assertThat(presentationActivity.waitingParticipants().size()).isEqualTo(2);
        assertThat(presentationActivity.registrationStatus()).isEqualTo(Activity.RegistrationStatus.WAITING_LIST);
    }
}
