package com.mcbot.servercontrol.versionmixin;

import com.mcbot.servercontrol.SweepSeam;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ToolAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Forge 1.20.1 has no sweep event (NeoForge's SweepAttackEvent): an attack sweeps when the held item can perform
 * SWORD_SWEEP, asked once in Player.attack. The sweep knocks the others back before it hurts them, so the incoming
 * damage guard alone cannot stop it; this answers no there while the body's single-target defense runs.
 */
@Mixin(Player.class)
abstract class PlayerSweepMixin {
    // canPerformAction is Forge's own method, never obfuscated: no refmap entry for the target.
    @Redirect(method="attack",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;canPerformAction(Lnet/minecraftforge/common/ToolAction;)Z",remap=false),require=1)
    private boolean mcbot$refuseSweep(ItemStack stack,ToolAction action) {
        return stack.canPerformAction(action)&&!SweepSeam.refuses((Player)(Object)this);
    }
}
