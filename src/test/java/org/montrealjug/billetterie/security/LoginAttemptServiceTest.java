// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptServiceTest {

    private Instant now = Instant.parse("2026-11-07T10:00:00Z");
    private final LoginAttemptService service = new LoginAttemptService(
        new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        }
    );

    @Test
    void a_username_is_locked_after_the_maximum_of_failures_whatever_its_case() {
        for (int i = 1; i < LoginAttemptService.MAX_FAILURES; i++) {
            service.failed("Julie");
            assertThat(service.isLocked("julie")).isFalse();
        }
        service.failed(" JULIE ");

        assertThat(service.isLocked("julie")).isTrue();
        assertThat(service.isLocked("someone-else")).isFalse();
    }

    @Test
    void the_lock_ends_when_the_failures_leave_the_window() {
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES; i++) {
            service.failed("julie");
        }
        now = now.plus(LoginAttemptService.WINDOW).minusSeconds(1);
        assertThat(service.isLocked("julie")).isTrue();

        now = now.plus(Duration.ofSeconds(1));
        assertThat(service.isLocked("julie")).isFalse();
    }

    @Test
    void a_success_forgets_the_failures() {
        for (int i = 1; i < LoginAttemptService.MAX_FAILURES; i++) {
            service.failed("julie");
        }
        service.succeeded("julie");
        service.failed("julie");

        assertThat(service.isLocked("julie")).isFalse();
    }

    @Test
    void a_missing_username_is_counted_without_error() {
        service.failed(null);

        assertThat(service.isLocked(null)).isFalse();
    }
}
