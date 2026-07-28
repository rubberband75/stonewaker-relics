package com.rubberband75.stonewakerrelics.player;

/** A player's own choice of which way Tunnel/Excavate open their second vertical layer. */
public enum VerticalPreference {
    AUTO("auto"),
    ALWAYS_UP("always-up"),
    ALWAYS_DOWN("always-down");

    private final String argument;

    VerticalPreference(String argument) {
        this.argument = argument;
    }

    /** The token used in {@code /stonewaker config vertical <argument>}. */
    public String argument() {
        return argument;
    }

    public static VerticalPreference fromArgument(String value) {
        for (VerticalPreference preference : values()) {
            if (preference.argument.equalsIgnoreCase(value)) {
                return preference;
            }
        }
        return null;
    }
}
