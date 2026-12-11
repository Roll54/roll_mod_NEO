package com.roll_54.roll_mod.compat.createcybernetics.sculk;

/** Every number of the Sculk Powered Regeneration Unit and the Sculk Injection, in one place. */
public final class SculkRegenConstants {

    /** Most sculk points a player can store. */
    public static final int MAX_SCULK_POINTS = 5000;
    /** Points one Sculk Injection adds. */
    public static final int POINTS_PER_INJECTION = 5000;
    /** Share of each hit the unit absorbs while it has points (0.15 = 15%). */
    public static final float DAMAGE_REDUCTION = 0.15F;
    /** Points spent per 1 HP of damage absorbed. */
    public static final float POINTS_PER_ABSORBED_HP = 10.0F;
    /** A hit that leaves the player at this many hearts or fewer covers the whole body in sculk. */
    public static final int FULL_COVERAGE_HEARTS = 10;
    /** Extra hearts while installed (one heart = 2 HP). */
    public static final int BONUS_HEARTS = 15;
    /**
     * Sculk pixels stay this long after the last hit before they start to dissolve (100 ticks = 5 s);
     * a hit within it adds its share to the coverage instead of replacing it.
     */
    public static final int OVERLAY_HOLD_TICKS = 100;
    /** Length of the burst started from the toggle wheel (600 ticks = 30 s). */
    public static final int BURST_TICKS = 600;
    /** Share of max HP healed every second of the burst, on top of normal regeneration. */
    public static final float BURST_HEAL_FRACTION = 0.05F;
    /** Wait after a burst ends before the next one (2400 ticks = 2 min). */
    public static final int BURST_COOLDOWN_TICKS = 2400;

    private SculkRegenConstants() {}
}
