// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LoginAttemptServiceTest {

    static final String ATTACKER = "203.0.113.7";
    static final String ADMIN_LAPTOP = "198.51.100.20";

    private Instant now = Instant.parse("2026-11-07T10:00:00Z");
    private final LoginAttemptService service = new LoginAttemptService(
        new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        }
    );

    @Test
    void a_username_is_locked_for_the_client_that_failed_too_often_whatever_its_case() {
        fail("Julie", ATTACKER, LoginAttemptService.MAX_FAILURES_PER_CLIENT - 1);
        assertThat(service.isLocked("julie", ATTACKER)).isFalse();

        service.failed(" JULIE ", ATTACKER);

        assertThat(service.isLocked("julie", ATTACKER)).isTrue();
        assertThat(service.isLocked("someone-else", ATTACKER)).isFalse();
    }

    @Test
    void the_real_user_still_signs_in_from_another_client() {
        // someone trying to lock the admin out
        fail("admin", ATTACKER, LoginAttemptService.MAX_FAILURES_PER_CLIENT * 3);

        assertThat(service.isLocked("admin", ATTACKER)).isTrue();
        assertThat(service.isLocked("admin", ADMIN_LAPTOP)).isFalse();
    }

    @Test
    void a_username_is_locked_for_everyone_after_too_many_failures_from_many_clients() {
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES_PER_USERNAME; i++) {
            service.failed("julie", "10.0.0." + i);
        }

        assertThat(service.isLocked("julie", ADMIN_LAPTOP)).isTrue();
    }

    @Test
    void the_lock_ends_when_the_failures_leave_the_window() {
        fail("julie", ATTACKER, LoginAttemptService.MAX_FAILURES_PER_CLIENT);
        now = now.plus(LoginAttemptService.WINDOW).minusSeconds(1);
        assertThat(service.isLocked("julie", ATTACKER)).isTrue();

        now = now.plus(Duration.ofSeconds(1));
        assertThat(service.isLocked("julie", ATTACKER)).isFalse();
    }

    @Test
    void a_success_forgets_the_failures_of_its_client() {
        fail("julie", ATTACKER, LoginAttemptService.MAX_FAILURES_PER_CLIENT - 1);
        service.succeeded("julie", ATTACKER);
        service.failed("julie", ATTACKER);

        assertThat(service.isLocked("julie", ATTACKER)).isFalse();
    }

    @Test
    void a_missing_username_or_client_is_counted_without_error() {
        service.failed(null, null);

        assertThat(service.isLocked(null, null)).isFalse();
    }

    @Test
    void the_client_is_the_address_given_by_the_proxy_else_the_connection() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("172.16.0.1");
        assertThat(LoginAttemptService.clientOf(request)).isEqualTo("172.16.0.1");

        request.addHeader(LoginAttemptService.CLIENT_IP_HEADER, ATTACKER);
        assertThat(LoginAttemptService.clientOf(request)).isEqualTo(ATTACKER);
    }

    private void fail(String username, String client, int times) {
        for (int i = 0; i < times; i++) {
            service.failed(username, client);
        }
    }
}
