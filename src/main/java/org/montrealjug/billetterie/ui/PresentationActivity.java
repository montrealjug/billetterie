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
    // the kind of workshop, for its ages (null: unknown, every child)
    org.montrealjug.billetterie.entity.WorkshopType workshopType
) {
    // the image chosen by an admin (an https address), else null: the image of the site for this workshop
    public String imageUrl() {
        return imagePath != null && imagePath.startsWith("https://") ? imagePath : null;
    }
}
