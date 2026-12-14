// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reads a list of volunteers exported from a spreadsheet: one column with the full name,
 * and optionally a second column with the email.
 * Accepts `;`, tab or `,` separated values, quoted fields, an optional header line and a UTF-8 BOM (Excel).
 */
public final class VolunteerCsvParser {

    public enum NameOrder {
        // "Tremblay Julie": the last word is the first name
        LAST_NAME_FIRST,
        // "Julie Tremblay": the first word is the first name
        FIRST_NAME_FIRST,
    }

    public record Row(String firstName, String lastName, String email) {}

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern HEADER = Pattern.compile(
        "(?i).*\\b(nom|name|pr[eé]nom|b[eé]n[eé]vole|volunteer)s?\\b.*"
    );

    private VolunteerCsvParser() {}

    /**
     * The text of an uploaded file: UTF-8 when valid, else Windows-1252,
     * the encoding of the "CSV" files saved by Excel on Windows (accents: "Hélène").
     */
    public static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    public static List<Row> parse(String content, NameOrder nameOrder) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        var lines = content
            .replace("﻿", "")
            .lines()
            .filter(line -> !line.isBlank())
            .toList();
        if (lines.isEmpty()) {
            return List.of();
        }
        // from the whole file: a header line has no separator at all
        var separator = separator(lines);
        var rows = new ArrayList<Row>();
        for (int i = 0; i < lines.size(); i++) {
            var cells = split(lines.get(i), separator);
            var name = cells.getFirst().strip();
            var email = cells.size() > 1 ? cells.get(1).strip() : "";
            // comma separated "Tremblay, Julie" without quotes: the second cell is the first name, not an email
            if (separator == ',' && !email.isEmpty() && !EMAIL.matcher(email).matches()) {
                name = name + ", " + email;
                email = cells.size() > 2 ? cells.get(2).strip() : "";
            }
            // a first line without email that looks like column titles
            if (i == 0 && email.isEmpty() && HEADER.matcher(name).matches()) {
                continue;
            }
            if (name.isEmpty()) {
                continue;
            }
            rows.add(toRow(name, EMAIL.matcher(email).matches() ? email.toLowerCase(Locale.ROOT) : null, nameOrder));
        }
        return rows;
    }

    // same person, whatever the case, the accents, the spaces or the order of the words ("Roy Camille" = "Camille Roy")
    public static boolean sameName(String name, String other) {
        return words(name).equals(words(other));
    }

    private static List<String> words(String name) {
        if (name == null) {
            return List.of();
        }
        var normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT);
        return Arrays.stream(normalized.split("[\\s,]+"))
            .filter(word -> !word.isEmpty())
            .sorted()
            .toList();
    }

    private static Row toRow(String name, String email, NameOrder nameOrder) {
        // "Tremblay, Julie": the comma tells which part is the last name
        var comma = name.indexOf(',');
        if (comma > 0) {
            return new Row(name.substring(comma + 1).strip(), name.substring(0, comma).strip(), email);
        }
        var words = name.strip().split("\\s+");
        if (words.length == 1) {
            return new Row("", words[0], email);
        }
        if (nameOrder == NameOrder.FIRST_NAME_FIRST) {
            return new Row(words[0], String.join(" ", Arrays.copyOfRange(words, 1, words.length)), email);
        }
        return new Row(
            words[words.length - 1],
            String.join(" ", Arrays.copyOfRange(words, 0, words.length - 1)),
            email
        );
    }

    private static char separator(List<String> lines) {
        if (lines.stream().anyMatch(line -> line.indexOf(';') >= 0)) {
            return ';';
        }
        if (lines.stream().anyMatch(line -> line.indexOf('\t') >= 0)) {
            return '\t';
        }
        return ',';
    }

    // splits a line on the separator, outside of double quotes ("" is an escaped quote)
    static List<String> split(String line, char separator) {
        var cells = new ArrayList<String>();
        var cell = new StringBuilder();
        var quoted = false;
        for (int i = 0; i < line.length(); i++) {
            var c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == separator && !quoted) {
                cells.add(cell.toString());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString());
        return cells;
    }
}
