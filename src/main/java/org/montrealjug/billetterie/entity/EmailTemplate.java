// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.entity;

import jakarta.persistence.*;
import java.time.Instant;

// admin customization of an email type: the whole email (subject, heading, body); no row = the default texts
@Entity
public class EmailTemplate {

    // `EmailModel.EmailType` name
    @Id
    private String type;

    @Column(length = 500)
    private String subject;

    // the big title of the HTML version
    @Column(length = 500)
    private String heading;

    @Column(columnDefinition = "TEXT")
    private String body;

    private Instant updateTime = Instant.now();

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getHeading() {
        return heading;
    }

    public void setHeading(String heading) {
        this.heading = heading;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Instant getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Instant updateTime) {
        this.updateTime = updateTime;
    }
}
