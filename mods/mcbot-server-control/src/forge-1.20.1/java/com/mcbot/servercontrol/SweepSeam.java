package com.mcbot.servercontrol;

import net.minecraft.world.entity.player.Player;

/** Version shim for MC 1.20.1: the sweep guard, called by PlayerSweepMixin (Forge 1.20.1 has no sweep event). */
public final class SweepSeam {
    private SweepSeam() { }

    /** True while the player's attack must not sweep (inside the body's single-target native defense). */
    public static boolean refuses(Player attacker) { return SurvivalActions.refusesNativeSweep(attacker); }
}
