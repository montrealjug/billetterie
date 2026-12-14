// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.montrealjug.billetterie.entity.Volunteer;
import org.montrealjug.billetterie.repository.VolunteerRepository;
import org.montrealjug.billetterie.security.SessionRevocationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A volunteer creates their account from an invitation emailed by an admin (OWASP Forgot Password cheat sheet):
 * a random token, single use, valid {@link #VALIDITY}; only its SHA-256 is stored, so the database alone can't
 * be used to create an account. The username is the volunteer's email address.
 */
@Service
public class VolunteerAccountService {

    static final Duration VALIDITY = Duration.ofDays(7);
    public static final String ACCOUNT_PAGE = "/volunteer-account/";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final VolunteerRepository volunteerRepository;
    private final VolunteerService volunteerService;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;
    private final Clock clock;

    @Autowired
    public VolunteerAccountService(
        VolunteerRepository volunteerRepository,
        VolunteerService volunteerService,
        PasswordEncoder passwordEncoder,
        SessionRevocationService sessionRevocationService
    ) {
        this(volunteerRepository, volunteerService, passwordEncoder, sessionRevocationService, Clock.systemUTC());
    }

    VolunteerAccountService(
        VolunteerRepository volunteerRepository,
        VolunteerService volunteerService,
        PasswordEncoder passwordEncoder,
        SessionRevocationService sessionRevocationService,
        Clock clock
    ) {
        this.volunteerRepository = volunteerRepository;
        this.volunteerService = volunteerService;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
        this.clock = clock;
    }

    public record Invitation(Volunteer volunteer, String token) {
        // the link of the email, from the base url
        public String linkPath() {
            return ACCOUNT_PAGE + token;
        }
    }

    /**
     * A new invitation for a volunteer without account: the previous one, if any, stops working.
     * @throws IllegalStateException if the volunteer has no email or already an account
     */
    @Transactional
    public Invitation invite(long volunteerId) {
        var volunteer = volunteerService.volunteer(volunteerId);
        if (!volunteer.hasEmail()) {
            throw new IllegalStateException("This volunteer has no email address");
        }
        if (volunteer.canSignIn()) {
            throw new IllegalStateException("This volunteer already has an account");
        }
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        volunteer.setAccountTokenHash(hash(token));
        volunteer.setAccountTokenExpiry(clock.instant().plus(VALIDITY));
        volunteerRepository.save(volunteer);
        return new Invitation(volunteer, token);
    }

    // the volunteer of a valid (known, not expired) invitation
    public Optional<Volunteer> invited(String token) {
        if (token == null || token.length() > 100) {
            return Optional.empty();
        }
        return (
            volunteerRepository
                .findByAccountTokenHash(hash(token))
                .filter(volunteer -> volunteer.getAccountTokenExpiry() != null)
                .filter(volunteer -> clock.instant().isBefore(volunteer.getAccountTokenExpiry()))
                .filter(Volunteer::hasEmail)
                // an account created meanwhile (by an admin) is never replaced
                .filter(volunteer -> !volunteer.canSignIn())
        );
    }

    /**
     * Creates the account of an invitation: username = the email address; the invitation can't be used again.
     * @throws IllegalArgumentException for a refused password (see {@link PasswordPolicy}) or a taken username
     * @throws IllegalStateException for an unknown or expired invitation
     */
    @Transactional
    public Volunteer createAccount(String token, String password, String confirmation) {
        var volunteer = invited(token).orElseThrow(() -> new IllegalStateException("This link is not valid anymore"));
        if (password == null || !password.equals(confirmation)) {
            throw new IllegalArgumentException("The two passwords are different");
        }
        var username = volunteer.getEmail();
        PasswordPolicy.check(username, password);
        volunteerRepository
            .findByUsernameIgnoreCase(username)
            .filter(other -> !other.getId().equals(volunteer.getId()))
            .ifPresent(other -> {
                throw new IllegalArgumentException("This email address is already the username of another volunteer");
            });
        var previousUsername = volunteer.getUsername();
        volunteer.setUsername(username);
        volunteer.setPasswordHash(passwordEncoder.encode(password));
        volunteer.setAccountTokenHash(null);
        volunteer.setAccountTokenExpiry(null);
        sessionRevocationService.revokeSessions(previousUsername);
        return volunteerRepository.save(volunteer);
    }

    static String hash(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
