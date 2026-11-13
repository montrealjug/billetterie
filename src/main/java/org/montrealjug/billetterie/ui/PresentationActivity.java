// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.ui;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalTime;
import java.util.List;
import org.montrealjug.billetterie.entity.Activity;
import org.montrealjug.billetterie.entity.ActivityParticipant;

public record PresentationActivity(
    Long id,
    @NotBlank String title,
    @NotBlank String description,
    int maxParticipants,
    int maxWaitingQueue,
    Integer totalParticipants,
    Integer totalWaitingQueue,
    List<ActivityParticipant> waitingParticipants,
    List<ActivityParticipant> participants,
    Activity.RegistrationStatus registrationStatus,
    LocalTime time,
    String imagePath,
    // the English title (null: the French `title`, see `bilingual_text.jte`)
    String titleEn,
    // the ages of the children (see `Activity.acceptsBornIn`); null: no limit
    Integer minAge,
    Integer maxAge
) {
    // the image chosen by an admin (an https address), else null: the image of the site for this workshop
    public String imageUrl() {
        return imagePath != null && imagePath.startsWith("https://") ? imagePath : null;
    }
}
