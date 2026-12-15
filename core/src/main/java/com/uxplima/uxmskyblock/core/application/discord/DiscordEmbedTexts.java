package com.uxplima.uxmskyblock.core.application.discord;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record DiscordEmbedTexts(Milestone milestone, Leaderboard leaderboard, Alliance alliance, Audit audit) {

    public DiscordEmbedTexts {
        Objects.requireNonNull(milestone, "milestone must not be null");
        Objects.requireNonNull(leaderboard, "leaderboard must not be null");
        Objects.requireNonNull(alliance, "alliance must not be null");
        Objects.requireNonNull(audit, "audit must not be null");
    }

    public record Milestone(
            String title,
            String description,
            String leaderField,
            String levelField,
            String membersField,
            String footer,
            int color) {}

    public record Leaderboard(
            String title,
            String line,
            String firstPlace,
            String secondPlace,
            String thirdPlace,
            String otherPlace,
            String empty,
            String footer,
            int color) {}

    public record Alliance(
            String title,
            String description,
            String allianceField,
            String actorField,
            String targetField,
            String footer,
            int color) {}

    public record Audit(String title, String footer, int highColor, int mediumColor, int lowColor) {}

    public static DiscordEmbedTexts english() {
        return new DiscordEmbedTexts(
                new Milestone(
                        "🌟 Island Level Milestone Reached!",
                        "Island **<island>** has achieved Level **<level>**!",
                        "Leader",
                        "Island Level",
                        "Members (<count>)",
                        "UXPLIMA Skyblock Milestones",
                        0xFFE66D),
                new Leaderboard(
                        "🏆 Top Islands Leaderboard: <metric>",
                        "<place> **<island>**: <score>",
                        "🥇",
                        "🥈",
                        "🥉",
                        "`#<rank>`",
                        "No leaderboard entries recorded.",
                        "UXPLIMA Skyblock Leaderboard",
                        0xFFA07A),
                new Alliance(
                        "⚔️ Diplomatic Event: <action>",
                        "Alliance update concerning **<alliance>**.",
                        "Alliance",
                        "Initiated By",
                        "Target",
                        "UXPLIMA Skyblock Diplomacy",
                        0x48CAE4),
                new Audit(
                        "🛡️ Staff Audit Alert [<severity>]: <event>",
                        "UXPLIMA Skyblock Administrative Audit",
                        0xFF6B8B,
                        0xFFA07A,
                        0x8A93A1));
    }

    private static final Pattern NAME = Pattern.compile("<([a-z]+)>");

    public static String fill(String template, Map<String, String> values) {
        Matcher names = NAME.matcher(template);
        StringBuilder filled = new StringBuilder(template.length());
        while (names.find()) {
            String value = values.get(names.group(1));
            names.appendReplacement(filled, Matcher.quoteReplacement(value != null ? value : names.group()));
        }
        names.appendTail(filled);
        return filled.toString();
    }
}
