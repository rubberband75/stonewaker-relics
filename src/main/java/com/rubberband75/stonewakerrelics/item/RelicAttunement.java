package com.rubberband75.stonewakerrelics.item;

public enum RelicAttunement {
    ATTUNED("Attuned"),
    UNBOUNDED("Unbounded");

    private final String displayName;

    RelicAttunement(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
