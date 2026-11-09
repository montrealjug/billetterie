// SPDX-License-Identifier: Apache-2.0
package org.montrealjug.billetterie.email;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/**
 * The text of an email, as the admins write it in the Emails page, turned into its HTML and plain text versions:
 * <ul>
 *   <li>{@code {variable}}: replaced by its value (the name of the parent, the event, a link...);</li>
 *   <li>a line with only {@code {block}}: replaced by a list (the children of the parent...);</li>
 *   <li>a line with only {@code [Label]({link})}: a button (HTML), or "Label : url" (plain text);</li>
 *   <li>a line with only {@code ---}: a separator;</li>
 *   <li>a line starting with {@code !!}: an alert, its title (before the first ":") bigger, bold and orange, the rest
 *   bold;</li>
 *   <li>{@code **text**}: bold;</li>
 *   <li>an empty line: a new paragraph.</li>
 * </ul>
 * Everything the admins and the users write is escaped in the HTML: the text is never read as HTML.
 */
public final class EmailBody {

    private static final Pattern BLOCK = Pattern.compile("^\\{(\\w+)}$");
    private static final Pattern BUTTON = Pattern.compile("^\\[([^\\]]+)]\\(([^)\\s]+)\\)$");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final String ORANGE = "#f0690a";
    private static final String BUTTON_STYLE =
        "display: inline-block; padding: 8px 16px; background: #f0690a; color: #ffffff; " +
        "text-decoration: none; border-radius: 6px;";

    // a part of an email computed from the data (e.g. the list of the children), in both versions
    public record Block(String html, String plain) {
        // links side by side, as small buttons in the HTML version
        public static Block buttons(List<Map.Entry<String, String>> buttons) {
            return buttonsBlock(buttons);
        }

        // one line per item, as a list in the HTML version
        public static Block list(List<String> items) {
            var html = new StringBuilder("<ul>");
            items.forEach(item -> html.append("<li>").append(HtmlUtils.htmlEscape(item)).append("</li>"));
            html.append("</ul>");
            return new Block(
                html.toString(),
                String.join(
                    "\n",
                    items
                        .stream()
                        .map(item -> "- " + item)
                        .toList()
                )
            );
        }
    }

    // small buttons side by side (the calendars of an event): "Label : url" lines in the plain text
    private static final String SMALL_BUTTON_STYLE =
        "display: inline-block; margin: 0 6px 6px 0; padding: 6px 12px; background: #ffffff; color: #f0690a; " +
        "border: 1px solid #f0690a; text-decoration: none; border-radius: 6px; font-size: 14px;";

    static Block buttonsBlock(List<Map.Entry<String, String>> buttons) {
        var html = new StringBuilder("<div>");
        var plain = new StringBuilder();
        for (var button : buttons) {
            if (!isWebLink(button.getValue())) {
                continue;
            }
            html.append("<a href=\"")
                .append(HtmlUtils.htmlEscape(button.getValue()))
                .append("\" target=\"_blank\" style=\"")
                .append(SMALL_BUTTON_STYLE)
                .append("\">")
                .append(HtmlUtils.htmlEscape(button.getKey()))
                .append("</a>");
            plain.append(button.getKey()).append(" : ").append(button.getValue()).append('\n');
        }
        html.append("</div>");
        return new Block(html.toString(), plain.toString().stripTrailing());
    }

    public record Rendered(String html, String plain) {}

    private EmailBody() {}

    public static Rendered render(String text, Map<String, String> variables, Map<String, Block> blocks) {
        var html = new StringBuilder();
        var plain = new StringBuilder();
        var paragraph = new ArrayList<String>();
        for (var rawLine : (text == null ? "" : text).replace("\r\n", "\n").split("\n", -1)) {
            var line = rawLine.strip();
            var block = BLOCK.matcher(line);
            var button = BUTTON.matcher(line);
            if (line.isEmpty()) {
                flush(paragraph, html, plain);
                plain.append('\n');
            } else if (block.matches() && blocks.containsKey(block.group(1))) {
                flush(paragraph, html, plain);
                var content = blocks.get(block.group(1));
                html.append("<tr><td>").append(content.html()).append("</td></tr>\n");
                plain.append(content.plain()).append('\n');
            } else if (button.matches() && isWebLink(EmailTexts.substitute(button.group(2), variables))) {
                flush(paragraph, html, plain);
                var label = EmailTexts.substitute(button.group(1), variables);
                var url = EmailTexts.substitute(button.group(2), variables);
                html.append("<tr><td class=\"with-top-bottom-padding\"><a href=\"")
                    .append(HtmlUtils.htmlEscape(url))
                    .append("\" target=\"_blank\" style=\"")
                    .append(BUTTON_STYLE)
                    .append("\">")
                    .append(HtmlUtils.htmlEscape(label))
                    .append("</a></td></tr>\n");
                plain.append(label).append(" : ").append(url).append('\n');
            } else if (line.startsWith("!!")) {
                flush(paragraph, html, plain);
                var alert = EmailTexts.substitute(line.substring(2).strip(), variables);
                var colon = alert.indexOf(':');
                // the title with its colon, as typed (« IMPORTANT : » in French, « IMPORTANT: » in English)
                var title = colon > 0 ? alert.substring(0, colon + 1) : alert;
                var rest = colon > 0 ? alert.substring(colon + 1).strip() : "";
                html.append("<tr><td style=\"padding: 8px 0;\"><span style=\"color: ")
                    .append(ORANGE)
                    .append("; font-size: 1.25em; font-weight: bold;\">⚠ ")
                    .append(HtmlUtils.htmlEscape(stripBold(title)))
                    .append("</span>");
                if (!rest.isEmpty()) {
                    html.append(" <strong>")
                        .append(HtmlUtils.htmlEscape(stripBold(rest)))
                        .append("</strong>");
                }
                html.append("</td></tr>\n");
                plain.append("⚠ ").append(stripBold(alert)).append('\n');
            } else if (line.equals("---")) {
                flush(paragraph, html, plain);
                html.append(
                    "<tr><td><hr style=\"border: none; border-top: 1px solid #ddd; margin: 1em 0;\"></td></tr>\n"
                );
                plain.append("---\n");
            } else {
                paragraph.add(EmailTexts.substitute(rawLine.stripTrailing(), variables));
            }
        }
        flush(paragraph, html, plain);
        return new Rendered(html.toString(), plain.toString().strip());
    }

    private static void flush(List<String> paragraph, StringBuilder html, StringBuilder plain) {
        if (paragraph.isEmpty()) {
            return;
        }
        html.append("<tr><td>")
            .append(
                String.join(
                    "<br>",
                    paragraph
                        .stream()
                        .map(line -> bold(HtmlUtils.htmlEscape(line.strip())))
                        .toList()
                )
            )
            .append("</td></tr>\n");
        paragraph.forEach(line -> plain.append(stripBold(line.strip())).append('\n'));
        paragraph.clear();
    }

    // **text** in bold, in an escaped line (the asterisks are not escaped: nothing else can be added)
    private static String bold(String escaped) {
        return BOLD.matcher(escaped).replaceAll("<strong>$1</strong>");
    }

    // the plain text keeps the words, without the asterisks
    private static String stripBold(String text) {
        return BOLD.matcher(text).replaceAll("$1");
    }

    // a button only links to a web page (never `javascript:` or another scheme)
    private static boolean isWebLink(String url) {
        return url.startsWith("https://") || url.startsWith("http://");
    }
}
