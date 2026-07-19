package com.rubberband75.stonewakerrelics.item;

public enum RelicPattern {
    BORE("Bore"),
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
