package com.rubberband75.stonewakerrelics.item;

public record RelicDefinition(RelicPattern pattern) {

    public String displayName() {
        return pattern.displayName() + " Relic";
    }
}
