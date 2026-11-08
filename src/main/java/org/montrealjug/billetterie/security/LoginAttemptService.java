// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.security;

import jakarta.servlet.http.HttpServletRequest;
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
 * Brute force protection of the sign in form (OWASP ASVS V2.2.1), without letting anyone lock the admins out:
 * <ul>
 *   <li>{@value #MAX_FAILURES_PER_CLIENT} failures for a username from one client lock this username for this
 *   client only: guessing from one computer stops, the real user keeps signing in from theirs;</li>
 *   <li>{@value #MAX_FAILURES_PER_USERNAME} failures for a username from any clients lock it for everyone: a
 *   distributed guessing stops too.</li>
 * </ul>
 * The locks last until their oldest failure leaves {@link #WINDOW}. The usernames are locked whether they exist or
 * not, so a lock tells nothing about the accounts. In memory, as the sessions: the app runs on a single machine.
 */
@Component
public class LoginAttemptService {

    static final int MAX_FAILURES_PER_CLIENT = 5;
    static final int MAX_FAILURES_PER_USERNAME = 50;
    static final Duration WINDOW = Duration.ofMinutes(15);
    // a bound to the memory used by an attacker trying many usernames: the expired entries are purged past it
    static final int MAX_TRACKED_KEYS = 20_000;
    private static final int MAX_KEY_PART_LENGTH = 100;
    // the address of the client, set by the Fly.io proxy (the app is only reachable through it)
    static final String CLIENT_IP_HEADER = "Fly-Client-IP";

    private final Clock clock;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(String username, String client) {
        return (
            count(clientKey(username, client)) >= MAX_FAILURES_PER_CLIENT ||
            count(usernameKey(username)) >= MAX_FAILURES_PER_USERNAME
        );
    }

    public void failed(String username, String client) {
        if (failures.size() >= MAX_TRACKED_KEYS) {
            purgeExpired();
        }
        record(clientKey(username, client));
        record(usernameKey(username));
    }

    // a success forgets the failures of this client (the ones of other clients still count)
    public void succeeded(String username, String client) {
        failures.remove(clientKey(username, client));
    }

    // the client of a request: the address given by the proxy, else the connection's one (local development)
    public static String clientOf(HttpServletRequest request) {
        var proxied = request.getHeader(CLIENT_IP_HEADER);
        return proxied == null || proxied.isBlank() ? request.getRemoteAddr() : proxied.strip();
    }

    private int count(String key) {
        var attempts = failures.get(key);
        if (attempts == null) {
            return 0;
        }
        synchronized (attempts) {
            removeExpired(attempts);
            return attempts.size();
        }
    }

    private void record(String key) {
        var attempts = failures.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            removeExpired(attempts);
            attempts.addLast(clock.instant());
        }
    }

    private void removeExpired(Deque<Instant> attempts) {
        var limit = clock.instant().minus(WINDOW);
        while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(limit)) {
            attempts.removeFirst();
        }
    }

    private void purgeExpired() {
        failures.values().removeIf(attempts -> {
            synchronized (attempts) {
                removeExpired(attempts);
                return attempts.isEmpty();
            }
        });
    }

    private static String usernameKey(String username) {
        return "user:" + normalize(username);
    }

    private static String clientKey(String username, String client) {
        return "client:" + normalize(client) + ":" + normalize(username);
    }

    // the usernames are case-insensitive (see `SecurityConfiguration.userDetailsService`)
    private static String normalize(String value) {
        var key = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        return key.length() > MAX_KEY_PART_LENGTH ? key.substring(0, MAX_KEY_PART_LENGTH) : key;
    }
}
