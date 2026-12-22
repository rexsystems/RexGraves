package me.rexsystems.rexGraves.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DirectionsTest {

    @Test
    void pointsRelativeToWhereThePlayerLooks() {
        // Yaw 0 looks at +z, so -x (west) is to the right
        assertEquals("↑", Directions.arrow(0f, 0, 10));
        assertEquals("→", Directions.arrow(0f, -10, 0));
        assertEquals("←", Directions.arrow(0f, 10, 0));
        assertEquals("↓", Directions.arrow(0f, 0, -10));
        assertEquals("↗", Directions.arrow(0f, -10, 10));
    }

    @Test
    void worksAcrossTheYawWrap() {
        assertEquals("↑", Directions.arrow(180f, 0, -10));
        assertEquals("↑", Directions.arrow(-180f, 0, -10));
        assertEquals("↑", Directions.arrow(-90f, 10, 0));
        assertEquals("↑", Directions.arrow(630f, 10, 0));
    }
}
