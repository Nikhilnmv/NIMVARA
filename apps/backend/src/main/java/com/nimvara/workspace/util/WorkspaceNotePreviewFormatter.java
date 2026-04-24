package com.nimvara.workspace.util;

import org.springframework.web.util.HtmlUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WorkspaceNotePreviewFormatter {

    private static final Pattern ORDERED_LIST_PATTERN = Pattern.compile("^\\d+\\.\\s+(.*)$");
    private static final Pattern UNORDERED_LIST_PATTERN = Pattern.compile("^[-*]\\s+(.*)$");
    private static final Pattern HEADING_PATTERN = Pattern.compile("^(#{1,3})\\s+(.*)$");
    private static final Pattern MARKDOWN_LINK_PATTERN = Pattern.compile("\\[(.+?)]\\((https?://[^\\s)]+)\\)");
    private static final Pattern INLINE_CODE_PATTERN = Pattern.compile("`([^`]+)`");
    private static final Pattern BOLD_PATTERN = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALIC_PATTERN = Pattern.compile("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)");

    private WorkspaceNotePreviewFormatter() {
    }

    public static String toHtml(String content) {
        if (content == null || content.isBlank()) {
            return "<p class=\"nv-note-prose__placeholder\">This note is empty. Use Edit note to start writing inside this module.</p>";
        }

        String normalized = content.replace("\r\n", "\n").replace('\r', '\n').strip();
        StringBuilder html = new StringBuilder();

        boolean inParagraph = false;
        boolean inUnorderedList = false;
        boolean inOrderedList = false;
        boolean inCodeBlock = false;
        boolean inBlockquote = false;

        for (String rawLine : normalized.split("\n", -1)) {
            String line = rawLine.stripTrailing();
            String trimmed = line.trim();

            if (trimmed.startsWith("```")) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                inOrderedList = closeTag(html, inOrderedList, "ol");
                inBlockquote = closeTag(html, inBlockquote, "blockquote");

                if (inCodeBlock) {
                    html.append("</code></pre>");
                    inCodeBlock = false;
                } else {
                    html.append("<pre><code>");
                    inCodeBlock = true;
                }
                continue;
            }

            if (inCodeBlock) {
                html.append(HtmlUtils.htmlEscape(line)).append('\n');
                continue;
            }

            if (trimmed.isBlank()) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                inOrderedList = closeTag(html, inOrderedList, "ol");
                inBlockquote = closeTag(html, inBlockquote, "blockquote");
                continue;
            }

            if ("---".equals(trimmed) || "***".equals(trimmed)) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                inOrderedList = closeTag(html, inOrderedList, "ol");
                inBlockquote = closeTag(html, inBlockquote, "blockquote");
                html.append("<hr>");
                continue;
            }

            Matcher headingMatcher = HEADING_PATTERN.matcher(trimmed);
            if (headingMatcher.matches()) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                inOrderedList = closeTag(html, inOrderedList, "ol");
                inBlockquote = closeTag(html, inBlockquote, "blockquote");

                int level = Math.min(headingMatcher.group(1).length(), 3);
                html.append("<h").append(level).append(">")
                        .append(formatInline(headingMatcher.group(2)))
                        .append("</h").append(level).append(">");
                continue;
            }

            if (trimmed.startsWith("> ")) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                inOrderedList = closeTag(html, inOrderedList, "ol");
                if (!inBlockquote) {
                    html.append("<blockquote>");
                    inBlockquote = true;
                }
                html.append("<p>").append(formatInline(trimmed.substring(2))).append("</p>");
                continue;
            }

            inBlockquote = closeTag(html, inBlockquote, "blockquote");

            Matcher orderedMatcher = ORDERED_LIST_PATTERN.matcher(trimmed);
            if (orderedMatcher.matches()) {
                inParagraph = closeParagraph(html, inParagraph);
                inUnorderedList = closeTag(html, inUnorderedList, "ul");
                if (!inOrderedList) {
                    html.append("<ol>");
                    inOrderedList = true;
                }
                html.append("<li>").append(formatInline(orderedMatcher.group(1))).append("</li>");
                continue;
            }

            Matcher unorderedMatcher = UNORDERED_LIST_PATTERN.matcher(trimmed);
            if (unorderedMatcher.matches()) {
                inParagraph = closeParagraph(html, inParagraph);
                inOrderedList = closeTag(html, inOrderedList, "ol");
                if (!inUnorderedList) {
                    html.append("<ul>");
                    inUnorderedList = true;
                }
                html.append("<li>").append(formatInline(unorderedMatcher.group(1))).append("</li>");
                continue;
            }

            inUnorderedList = closeTag(html, inUnorderedList, "ul");
            inOrderedList = closeTag(html, inOrderedList, "ol");

            if (!inParagraph) {
                html.append("<p>");
                inParagraph = true;
            } else {
                html.append("<br>");
            }
            html.append(formatInline(trimmed));
        }

        inParagraph = closeParagraph(html, inParagraph);
        inUnorderedList = closeTag(html, inUnorderedList, "ul");
        inOrderedList = closeTag(html, inOrderedList, "ol");
        inBlockquote = closeTag(html, inBlockquote, "blockquote");

        if (inCodeBlock) {
            html.append("</code></pre>");
        }

        return html.toString();
    }

    public static String summarize(String content) {
        if (content == null || content.isBlank()) {
            return "Empty note";
        }

        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        for (String rawLine : normalized.split("\n")) {
            String trimmed = rawLine.trim();
            if (trimmed.isBlank() || trimmed.startsWith("```")) {
                continue;
            }

            String cleaned = trimmed
                    .replaceFirst("^#{1,3}\\s+", "")
                    .replaceFirst("^[-*]\\s+", "")
                    .replaceFirst("^\\d+\\.\\s+", "")
                    .replaceFirst("^>\\s+", "")
                    .replace("**", "")
                    .replace("*", "")
                    .replace("`", "")
                    .trim();

            if (!cleaned.isBlank()) {
                return abbreviate(cleaned, 68);
            }
        }

        return "Draft note";
    }

    private static String abbreviate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, Math.max(0, maxLength - 1)).trim() + "…";
    }

    private static boolean closeParagraph(StringBuilder html, boolean open) {
        if (open) {
            html.append("</p>");
        }
        return false;
    }

    private static boolean closeTag(StringBuilder html, boolean open, String tag) {
        if (open) {
            html.append("</").append(tag).append(">");
        }
        return false;
    }

    private static String formatInline(String raw) {
        String escaped = HtmlUtils.htmlEscape(raw);
        escaped = replaceAll(MARKDOWN_LINK_PATTERN, escaped,
                "<a href=\"$2\" target=\"_blank\" rel=\"noreferrer noopener\">$1</a>");
        escaped = replaceAll(INLINE_CODE_PATTERN, escaped, "<code>$1</code>");
        escaped = replaceAll(BOLD_PATTERN, escaped, "<strong>$1</strong>");
        escaped = replaceAll(ITALIC_PATTERN, escaped, "<em>$1</em>");
        return escaped;
    }

    private static String replaceAll(Pattern pattern, String input, String replacement) {
        Matcher matcher = pattern.matcher(input);
        return matcher.replaceAll(replacement);
    }
}
