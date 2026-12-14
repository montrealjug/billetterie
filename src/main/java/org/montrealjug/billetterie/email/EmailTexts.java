// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The editable texts of an email, the whole email: its subject, its heading (the big title of the HTML version) and
 * its body (see {@link EmailBody} for what it can contain). `{variable}` placeholders are replaced by the values of
 * `Email.variables()` (unknown ones are kept as is).
 */
public record EmailTexts(String subject, String heading, String body) {
    public static final EmailTexts NONE = new EmailTexts("", "", "");

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    public EmailTexts {
        subject = subject == null ? "" : subject;
        heading = heading == null ? "" : heading;
        body = body == null ? "" : body;
    }

    // the subject and the heading with their values; the body is rendered with its blocks (see `EmailBody`)
    public EmailTexts withVariables(Map<String, String> variables) {
        return new EmailTexts(
            substitute(subject, variables),
            substitute(heading, variables),
            substitute(body, variables)
        );
    }

    public static String substitute(String text, Map<String, String> variables) {
        if (text == null || text.isEmpty() || variables.isEmpty()) {
            return text;
        }
        return VARIABLE.matcher(text).replaceAll(match ->
            Matcher.quoteReplacement(variables.getOrDefault(match.group(1), match.group()))
        );
    }
}
