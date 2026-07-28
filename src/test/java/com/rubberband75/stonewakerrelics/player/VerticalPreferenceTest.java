package com.rubberband75.stonewakerrelics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class VerticalPreferenceTest {

    @Test
    void fromArgumentRoundTripsEveryValueCaseInsensitively() {
        for (VerticalPreference preference : VerticalPreference.values()) {
            assertEquals(preference, VerticalPreference.fromArgument(preference.argument()));
            assertEquals(preference, VerticalPreference.fromArgument(preference.argument().toUpperCase()));
        }
    }

    @Test
    void fromArgumentRejectsUnknownTokens() {
        assertNull(VerticalPreference.fromArgument("sideways"));
        assertNull(VerticalPreference.fromArgument(""));
    }
}
