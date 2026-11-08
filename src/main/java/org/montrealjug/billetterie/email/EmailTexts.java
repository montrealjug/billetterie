// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

// the editable texts of an email: subject, plus an intro and an outro around the generated content.
// `{variable}` placeholders are replaced by the values of `Email.variables()` (unknown ones are kept as is)
public record EmailTexts(String subject, String intro, String outro) {
    // no intro/outro: templates render exactly as before the texts were editable
    public static final EmailTexts NONE = new EmailTexts("", "", "");

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    public EmailTexts {
        subject = subject == null ? "" : subject;
        intro = intro == null ? "" : intro;
        outro = outro == null ? "" : outro;
    }

    public EmailTexts withVariables(Map<String, String> variables) {
        return new EmailTexts(
            substitute(subject, variables),
            substitute(intro, variables),
            substitute(outro, variables)
        );
    }

    public boolean hasIntro() {
        return !intro.isBlank();
    }

    public boolean hasOutro() {
        return !outro.isBlank();
    }

    public String introHtml() {
        return toHtml(intro);
    }

    public String outroHtml() {
        return toHtml(outro);
    }

    public static String substitute(String text, Map<String, String> variables) {
        if (text == null || text.isEmpty() || variables.isEmpty()) {
            return text;
        }
        return VARIABLE.matcher(text).replaceAll(match ->
            Matcher.quoteReplacement(variables.getOrDefault(match.group(1), match.group()))
        );
    }

    // plain text typed by an admin: escaped, line breaks kept
    public static String toHtml(String text) {
        return HtmlUtils.htmlEscape(text.strip()).replace("\r\n", "\n").replace("\n", "<br>");
    }
}
