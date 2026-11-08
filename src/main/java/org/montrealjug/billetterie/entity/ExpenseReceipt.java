// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// an expense of a volunteer, reviewed by an admin, then reimbursed by an organizer; its receipt (photo or PDF) is
// emailed to the team when sent (see `ExpenseService`), never kept by the site
@Entity
public class ExpenseReceipt {

    public enum Status {
        PENDING,
        APPROVED,
        REJECTED,
    }

    // the accepted files, recognized by their first bytes (never by their name or the browser's content type)
    public enum FileType {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp"),
        PDF("application/pdf", "pdf");

        private final String contentType;
        private final String extension;

        FileType(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }

        public String contentType() {
            return contentType;
        }

        public String extension() {
            return extension;
        }

        public boolean isImage() {
            return this != PDF;
        }

        public static Optional<FileType> detect(byte[] content) {
            if (content == null) {
                return Optional.empty();
            }
            if (startsWith(content, 0, 0xFF, 0xD8, 0xFF)) {
                return Optional.of(JPEG);
            }
            if (startsWith(content, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
                return Optional.of(PNG);
            }
            if (startsWith(content, 0, 'R', 'I', 'F', 'F') && startsWith(content, 8, 'W', 'E', 'B', 'P')) {
                return Optional.of(WEBP);
            }
            if (startsWith(content, 0, '%', 'P', 'D', 'F', '-')) {
                return Optional.of(PDF);
            }
            return Optional.empty();
        }

        private static boolean startsWith(byte[] content, int offset, int... expected) {
            if (content.length < offset + expected.length) {
                return false;
            }
            for (int i = 0; i < expected.length; i++) {
                if ((content[offset + i] & 0xFF) != expected[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Volunteer volunteer;

    // the event of the expense, if any (kept, without event, when the event is deleted)
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Event event;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 300)
    private String description;

    // the date written on the receipt
    @Column(nullable = false)
    private LocalDate purchaseDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FileType fileType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    @Column(nullable = false, updatable = false)
    private Instant creationTime = Instant.now();

    private Instant reviewTime;

    // the admin's username
    private String reviewer;

    @Column(columnDefinition = "TEXT")
    private String rejectionReason;

    // an approved expense paid back to the volunteer: the organizer who did it (free text, a first name) and when
    @Column(length = 100)
    private String reimbursedBy;

    private Instant reimbursedTime;

    public boolean isReimbursed() {
        return reimbursedTime != null;
    }

    // approved, not paid back yet
    public boolean isToReimburse() {
        return status == Status.APPROVED && !isReimbursed();
    }

    public String getReimbursedBy() {
        return reimbursedBy;
    }

    public Instant getReimbursedTime() {
        return reimbursedTime;
    }

    public void reimburse(String reimbursedBy, Instant reimbursedTime) {
        this.reimbursedBy = reimbursedBy;
        this.reimbursedTime = reimbursedTime;
    }

    public boolean isPending() {
        return status == Status.PENDING;
    }

    public Long getId() {
        return id;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public void setVolunteer(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public void setPurchaseDate(LocalDate purchaseDate) {
        this.purchaseDate = purchaseDate;
    }

    public FileType getFileType() {
        return fileType;
    }

    public void setFileType(FileType fileType) {
        this.fileType = fileType;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    public Instant getReviewTime() {
        return reviewTime;
    }

    public void setReviewTime(Instant reviewTime) {
        this.reviewTime = reviewTime;
    }

    public String getReviewer() {
        return reviewer;
    }

    public void setReviewer(String reviewer) {
        this.reviewer = reviewer;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }
}
