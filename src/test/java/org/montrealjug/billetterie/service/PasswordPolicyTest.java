// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = { "correct horse battery", "Atelier-Robot-2026", "éléphant", "8 chars!" })
    void a_long_enough_uncommon_password_is_accepted(String password) {
        assertThatCode(() -> PasswordPolicy.check("julie", password)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "short", "1234567" })
    void a_short_password_is_refused(String password) {
        assertThatThrownBy(() -> PasswordPolicy.check("julie", password)).hasMessageContaining("at least 8");
    }

    @ParameterizedTest
    @ValueSource(strings = { "password", "PASSWORD", "12345678", "azertyuiop", "Devoxx4Kids", "motdepasse" })
    void a_common_password_is_refused(String password) {
        assertThatThrownBy(() -> PasswordPolicy.check("julie", password)).hasMessageContaining("too common");
    }

    @ParameterizedTest
    @ValueSource(strings = { "julie-2026", "JULIEJULIE", "my-julie-pass" })
    void a_password_with_the_username_is_refused(String password) {
        assertThatThrownBy(() -> PasswordPolicy.check("julie", password)).hasMessageContaining("username");
    }

    @org.junit.jupiter.api.Test
    void a_password_longer_than_what_bcrypt_reads_is_refused() {
        // 37 two-byte characters: 74 bytes
        assertThatThrownBy(() -> PasswordPolicy.check("julie", "é".repeat(37))).hasMessageContaining("72 bytes");
        assertThatCode(() -> PasswordPolicy.check("julie", "é".repeat(36))).doesNotThrowAnyException();
    }
}
