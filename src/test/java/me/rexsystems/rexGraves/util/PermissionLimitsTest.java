package me.rexsystems.rexGraves.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PermissionLimitsTest {

    private static final String PREFIX = "rexgraves.limit.";

    @Test
    void highestNumberWins() {
        assertEquals(5, PermissionLimits.best(List.of(PREFIX + "2", PREFIX + "5", "rexgraves.use"), PREFIX, 1));
    }

    @Test
    void zeroMeansUnlimited() {
        assertEquals(0, PermissionLimits.best(List.of(PREFIX + "2", PREFIX + "0"), PREFIX, 1));
    }

    @Test
    void fallsBackWithoutAUsableNumber() {
        assertEquals(3, PermissionLimits.best(List.of(PREFIX + "*", PREFIX + "-4", "other"), PREFIX, 3));
    }
}
