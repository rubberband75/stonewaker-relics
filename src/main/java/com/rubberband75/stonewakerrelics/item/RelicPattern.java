package com.rubberband75.stonewakerrelics.item;

public enum RelicPattern {
    BORE("Bore"),
    TUNNEL("Tunnel"),
    STAIRS("Stairs"),
    FAULT("Fault"),
    SHATTER("Shatter");

    private final String displayName;

    RelicPattern(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
