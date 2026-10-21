package com.mcbot.servercontrol;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Version shim for MC 1.20.1: vanilla's path cell types (PathType since 1.20.5, BlockPathTypes before; same constant
 * names). The shared code holds them in {@code var} locals and compares with these constants (see {@link Version}).
 */
final class VersionPath {
    private VersionPath() {}

    static final BlockPathTypes OPEN = BlockPathTypes.OPEN, WALKABLE = BlockPathTypes.WALKABLE, BLOCKED = BlockPathTypes.BLOCKED,
        WATER = BlockPathTypes.WATER, WATER_BORDER = BlockPathTypes.WATER_BORDER,
        DANGER_FIRE = BlockPathTypes.DANGER_FIRE, DAMAGE_FIRE = BlockPathTypes.DAMAGE_FIRE,
        DANGER_POWDER_SNOW = BlockPathTypes.DANGER_POWDER_SNOW, POWDER_SNOW = BlockPathTypes.POWDER_SNOW,
        DANGER_OTHER = BlockPathTypes.DANGER_OTHER, DAMAGE_OTHER = BlockPathTypes.DAMAGE_OTHER;

    /** What a walking mob makes of this block (the blocks around decide; 1.20.1 does not ask the mob). */
    static BlockPathTypes typeAt(Mob mob, BlockPos pos) { return WalkNodeEvaluator.getBlockPathTypeStatic(mob.level(), pos.mutable()); }
}
