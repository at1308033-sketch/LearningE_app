package com.learninge.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ThemeModeTest {

    @Test
    public void unknownOrMissingKeyFollowsSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null));
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("blue"));
    }

    @Test
    public void keyRoundTripsForEveryMode() {
        for (ThemeMode mode : ThemeMode.values()) {
            assertEquals(mode, ThemeMode.fromKey(mode.key()));
        }
    }

    @Test
    public void storedKeysStayStable() {
        assertEquals("system", ThemeMode.SYSTEM.key());
        assertEquals("light", ThemeMode.LIGHT.key());
        assertEquals("dark", ThemeMode.DARK.key());
    }
}
