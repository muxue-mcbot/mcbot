package com.mcbot.servercontrol.versionmixin;

import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 1.20.1 has no getter for the one player a dropped item is meant for (1.21's ItemEntity.getTarget). */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
    @Accessor("target") UUID mcbot$target();
}
