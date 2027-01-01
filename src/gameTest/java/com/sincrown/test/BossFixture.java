package com.sincrown.test;

import com.sincrown.config.SinCrownConfig;

/** Keep boss mechanics probes at a known incoming damage after the pack's skill bonus. */
public final class BossFixture {
    private BossFixture() {}

    public static float shadowInput(float incoming) {
        return SinCrownConfig.CROWN_DOMINANCE.get() ? incoming / 1.5f : incoming;
    }

    public static double health(double base) {
        return Math.min(SinCrownConfig.BOSS_CAP.get(), base * SinCrownConfig.BOSS_HEALTH.get());
    }

    public static double attack(double base) {
        return base * SinCrownConfig.BOSS_DAMAGE.get();
    }
}
