// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * The passwords the admins give to the volunteers (OWASP ASVS V2.1, NIST SP 800-63B): long enough, not one of
 * the most common ones, not the username; no composition rule (they make passwords weaker, not stronger).
 */
final class PasswordPolicy {

    static final int MIN_LENGTH = 8;
    // BCrypt only reads the first 72 bytes: a longer password would be checked on its start only
    static final int MAX_BYTES = 72;

    // the most used passwords, and the obvious ones for this site
    private static final Set<String> COMMON = Set.of(
        "password",
        "password1",
        "password123",
        "passw0rd",
        "12345678",
        "123456789",
        "1234567890",
        "87654321",
        "11111111",
        "00000000",
        "qwertyui",
        "qwertyuiop",
        "azertyui",
        "azertyuiop",
        "iloveyou",
        "sunshine",
        "baseball",
        "football",
        "welcome1",
        "motdepasse",
        "bienvenue",
        "benevole",
        "bénévole",
        "volunteer",
        "volunteers",
        "devoxx4kids",
        "devoxx4kidsqc",
        "montrealjug",
        "billetterie"
    );

    private PasswordPolicy() {}

    static void check(String username, String password) {
        if (password.codePointCount(0, password.length()) < MIN_LENGTH) {
            throw new IllegalArgumentException("The password needs at least " + MIN_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("The password is too long (" + MAX_BYTES + " bytes at most)");
        }
        var lowerCase = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(lowerCase)) {
            throw new IllegalArgumentException("This password is too common, choose another one");
        }
        if (username != null && lowerCase.contains(username.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("The password can't contain the username");
        }
    }
}
