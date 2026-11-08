// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.montrealjug.billetterie.service.VolunteerCsvParser.NameOrder.FIRST_NAME_FIRST;
import static org.montrealjug.billetterie.service.VolunteerCsvParser.NameOrder.LAST_NAME_FIRST;

import org.junit.jupiter.api.Test;
import org.montrealjug.billetterie.service.VolunteerCsvParser.Row;

class VolunteerCsvParserTest {

    @Test
    void parse_should_read_one_full_name_per_line_last_name_first() {
        var rows = VolunteerCsvParser.parse("Tremblay Julie\nDybman Lloret Olivia\n", LAST_NAME_FIRST);

        assertThat(rows).containsExactly(new Row("Julie", "Tremblay", null), new Row("Olivia", "Dybman Lloret", null));
    }

    @Test
    void parse_should_read_first_name_first_when_asked() {
        assertThat(VolunteerCsvParser.parse("Julie Tremblay", FIRST_NAME_FIRST)).containsExactly(
            new Row("Julie", "Tremblay", null)
        );
    }

    @Test
    void parse_should_skip_the_header_blank_lines_and_the_excel_bom() {
        var rows = VolunteerCsvParser.parse("﻿Nom et prénom\r\n\r\nRoy Camille\r\n", LAST_NAME_FIRST);

        assertThat(rows).containsExactly(new Row("Camille", "Roy", null));
    }

    @Test
    void parse_should_read_an_optional_email_column_with_any_separator() {
        assertThat(VolunteerCsvParser.parse("Roy Camille;Camille@Example.com", LAST_NAME_FIRST)).containsExactly(
            new Row("Camille", "Roy", "camille@example.com")
        );
        assertThat(VolunteerCsvParser.parse("Roy Camille\tcamille@example.com", LAST_NAME_FIRST)).containsExactly(
            new Row("Camille", "Roy", "camille@example.com")
        );
        assertThat(VolunteerCsvParser.parse("Roy Camille,camille@example.com", LAST_NAME_FIRST)).containsExactly(
            new Row("Camille", "Roy", "camille@example.com")
        );
    }

    @Test
    void parse_should_find_the_separator_after_a_header_line_without_separator() {
        assertThat(
            VolunteerCsvParser.parse("Nom et prénom\nRoy Camille\nTremblay Julie;julie@example.com", LAST_NAME_FIRST)
        ).containsExactly(new Row("Camille", "Roy", null), new Row("Julie", "Tremblay", "julie@example.com"));
    }

    @Test
    void parse_should_use_the_comma_of_a_name_to_split_last_and_first_names() {
        // quoted, in a ; separated file
        assertThat(
            VolunteerCsvParser.parse("\"Gagnon, Marie-Ève\";marie@example.com", FIRST_NAME_FIRST)
        ).containsExactly(new Row("Marie-Ève", "Gagnon", "marie@example.com"));
        // not quoted, in a comma separated file: the second cell is not an email, it is the first name
        assertThat(VolunteerCsvParser.parse("Gagnon, Marie-Ève", FIRST_NAME_FIRST)).containsExactly(
            new Row("Marie-Ève", "Gagnon", null)
        );
    }

    @Test
    void parse_should_keep_a_single_word_as_last_name_and_ignore_an_invalid_email() {
        assertThat(VolunteerCsvParser.parse("Madonna;not-an-email", LAST_NAME_FIRST)).containsExactly(
            new Row("", "Madonna", null)
        );
    }

    @Test
    void parse_should_return_nothing_for_an_empty_content() {
        assertThat(VolunteerCsvParser.parse(null, LAST_NAME_FIRST)).isEmpty();
        assertThat(VolunteerCsvParser.parse("  \n ", LAST_NAME_FIRST)).isEmpty();
    }

    @Test
    void decode_should_read_utf8_and_fall_back_to_the_excel_encoding() {
        assertThat(
            VolunteerCsvParser.decode("Côté Hélène".getBytes(java.nio.charset.StandardCharsets.UTF_8))
        ).isEqualTo("Côté Hélène");
        assertThat(
            VolunteerCsvParser.decode("Côté Hélène".getBytes(java.nio.charset.Charset.forName("windows-1252")))
        ).isEqualTo("Côté Hélène");
    }

    @Test
    void split_should_handle_quotes_and_escaped_quotes() {
        assertThat(VolunteerCsvParser.split("\"a;b\";\"say \"\"hi\"\"\";c", ';')).containsExactly(
            "a;b",
            "say \"hi\"",
            "c"
        );
    }

    @Test
    void sameName_should_ignore_case_accents_spaces_and_word_order() {
        assertThat(VolunteerCsvParser.sameName("Roy Camille", "camille  ROY")).isTrue();
        assertThat(VolunteerCsvParser.sameName("Côté Éloïse", "Eloise Cote")).isTrue();
        assertThat(VolunteerCsvParser.sameName("Roy Camille", "Roy Julie")).isFalse();
    }
}
