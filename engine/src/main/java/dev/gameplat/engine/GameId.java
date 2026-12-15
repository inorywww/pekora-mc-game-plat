package dev.gameplat.engine;

import java.util.regex.Pattern;

/** Stable game key shared by registration and saved sessions, independent of display names. */
public record GameId(String value) {
    private static final Pattern VALID = Pattern.compile("[a-z][a-z0-9_]*");

    public GameId {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid game id: " + value);
        }
    }
}
