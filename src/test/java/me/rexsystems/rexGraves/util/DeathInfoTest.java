package me.rexsystems.rexGraves.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeathInfoTest {

    @Test
    void readableCause() {
        assertEquals("Entity attack", DeathInfo.pretty("ENTITY_ATTACK"));
        assertEquals("Fall", DeathInfo.pretty("FALL"));
    }

    @Test
    void mobNamesCannotAddTags() {
        assertEquals("click:run_command:'/op me'Bob", DeathInfo.safe("<click:run_command:'/op me'>Bob"));
        assertEquals("cBob", DeathInfo.safe("&cBob"));
        assertEquals(48, DeathInfo.safe("x".repeat(500)).length());
    }
}
