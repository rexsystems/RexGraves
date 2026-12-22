package me.rexsystems.rexGraves.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExperienceUtilsTest {

    @Test
    void everyLevelSurvivesTheRoundTrip() {
        for (int level = 0; level <= 500; level++) {
            int points = ExperienceUtils.getExpFromLevel(level);
            assertEquals(level, ExperienceUtils.getLevelFromExp(points), 1e-9, "level " + level);
            assertEquals(level, (int) ExperienceUtils.getLevelFromExp(points + ExperienceUtils.getExpToNext(level) - 1));
        }
    }
}
