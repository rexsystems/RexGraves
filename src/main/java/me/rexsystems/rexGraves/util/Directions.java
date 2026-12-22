package me.rexsystems.rexGraves.util;

/**
 * Arrow that points from where a player looks towards a target.
 */
public final class Directions {

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private Directions() {
    }

    /**
     * @param yaw Minecraft yaw: 0 looks at +z, 90 at -x
     * @param dx  target x minus player x
     * @param dz  target z minus player z
     */
    public static String arrow(float yaw, double dx, double dz) {
        double target = Math.toDegrees(Math.atan2(-dx, dz));
        int step = (int) Math.round((target - yaw) / 45.0);
        return ARROWS[Math.floorMod(step, ARROWS.length)];
    }
}
