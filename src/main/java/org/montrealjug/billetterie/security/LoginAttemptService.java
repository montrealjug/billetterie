// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Brute force protection of the sign in form (OWASP ASVS V2.2.1): after {@value #MAX_FAILURES} failures for a
 * username within {@link #WINDOW}, its sign in is refused until the oldest failure leaves the window.
 * The usernames are locked whether they exist or not, so the lock tells nothing about the accounts; it is
 * temporary, so locking someone out on purpose only lasts {@link #WINDOW}.
 * In memory, as the sessions: the app runs on a single machine.
 */
@Component
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    // a bound to the memory used by an attacker trying many usernames: the expired entries are purged past it
    static final int MAX_TRACKED_USERNAMES = 10_000;
    private static final int MAX_USERNAME_LENGTH = 100;

    private final Clock clock;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(String username) {
        var attempts = failures.get(key(username));
        if (attempts == null) {
            return false;
        }
        synchronized (attempts) {
            removeExpired(attempts);
            return attempts.size() >= MAX_FAILURES;
        }
    }

    public void failed(String username) {
        if (failures.size() >= MAX_TRACKED_USERNAMES) {
            purgeExpired();
        }
        var attempts = failures.computeIfAbsent(key(username), ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            removeExpired(attempts);
            attempts.addLast(clock.instant());
        }
    }

    public void succeeded(String username) {
        failures.remove(key(username));
    }

    private void removeExpired(Deque<Instant> attempts) {
        var limit = clock.instant().minus(WINDOW);
        while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(limit)) {
            attempts.removeFirst();
        }
    }

    private void purgeExpired() {
        failures
            .values()
            .removeIf(attempts -> {
                synchronized (attempts) {
                    removeExpired(attempts);
                    return attempts.isEmpty();
                }
            });
    }

    // the usernames are case-insensitive (see `SecurityConfiguration.userDetailsService`)
    private static String key(String username) {
        var key = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        return key.length() > MAX_USERNAME_LENGTH ? key.substring(0, MAX_USERNAME_LENGTH) : key;
    }
}
