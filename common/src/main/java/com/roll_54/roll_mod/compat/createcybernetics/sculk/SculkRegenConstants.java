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

    private SculkRegenConstants() {}
}
