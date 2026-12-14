package com.mcbot.servercontrol.versionmixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A creeper's private fuse length and explosion radius; reflection by name would miss them under Forge's SRG names. */
@Mixin(Creeper.class)
public interface CreeperAccessor {
    @Accessor("maxSwell") int mcbot$maxSwell();
    @Accessor("explosionRadius") int mcbot$explosionRadius();
}
