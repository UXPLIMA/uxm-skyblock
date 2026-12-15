package com.uxplima.uxmskyblock.core.domain.message;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class MessagePayload {

    private static final char PAIR = '\u001f';
    private static final char BETWEEN = '\u001e';

    private MessagePayload() {}

    public static String pack(Map<String, String> values) {
        Objects.requireNonNull(values, "values must not be null");
        StringBuilder packed = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            if (!packed.isEmpty()) {
                packed.append(BETWEEN);
            }
            packed.append(strip(entry.getKey())).append(PAIR).append(strip(entry.getValue()));
        }
        return packed.toString();
    }

    public static Map<String, String> unpack(String packed) {
        Objects.requireNonNull(packed, "packed must not be null");
        Map<String, String> values = new LinkedHashMap<>();
        if (packed.isEmpty()) {
            return values;
        }
        if (packed.indexOf(PAIR) < 0) {
            values.put("body", packed);
            return values;
        }
        for (String pair : packed.split(String.valueOf(BETWEEN), -1)) {
            int at = pair.indexOf(PAIR);
            if (at <= 0) {
                continue;
            }
            values.put(pair.substring(0, at), pair.substring(at + 1));
        }
        return values;
    }

    private static String strip(String raw) {
        return raw.replace(PAIR, ' ').replace(BETWEEN, ' ');
    }
}
