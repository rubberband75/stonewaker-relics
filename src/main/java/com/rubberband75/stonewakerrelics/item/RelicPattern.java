package com.rubberband75.stonewakerrelics.item;

public enum RelicPattern {
    TUNNEL("Tunnel"),
    ASCEND("Ascend"),
    DESCEND("Descend"),
    EXCAVATE("Excavate");

    private final String displayName;

    RelicPattern(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
