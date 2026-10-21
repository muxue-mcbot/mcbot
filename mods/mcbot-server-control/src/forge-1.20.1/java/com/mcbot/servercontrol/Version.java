package com.mcbot.servercontrol;

import com.mcbot.servercontrol.versionmixin.CreeperAccessor;
import com.mcbot.servercontrol.versionmixin.ItemEntityAccessor;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/**
 * Version shim for MC 1.20.1 Forge (version folder forge-1.20.1): small vanilla calls whose names or signatures differ
 * between the game versions the core supports. Every version folder has a class of this name with the same methods;
 * the shared code calls it and each build compiles exactly one (docs/forge_1201_port.md).
 */
final class Version {
    private Version() {}

    /** How far the player reaches blocks, from the eyes (Forge's reach attribute). */
    static double blockReach(Player player) { return player.getBlockReach(); }

    /** How far the player reaches entities, from the eyes. */
    static double entityReach(Player player) { return player.getEntityReach(); }

    /** Whether the entity's bounding box is within the player's entity reach, as vanilla checks an attack or interaction. */
    static boolean canReachEntity(Player player, Entity entity) { return player.canReach(entity, 0); }

    /** Same item with the same data (components since 1.20.5, NBT before): two stacks that would merge. */
    static boolean sameItem(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameTags(a, b); }

    /** Whether the held tool gets drops from this block here (Forge's position-sensitive check). */
    static boolean correctToolForDrops(Player player, BlockState state, Level level, BlockPos pos) { return state.canHarvestBlock(level, pos, player); }

    /** Whether a waterloggable block takes this fluid from this player's bucket (1.20.1 does not ask who holds it). */
    static boolean canPlaceLiquid(LiquidBlockContainer block, Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return block.canPlaceLiquid(level, pos, state, fluid);
    }

    /** Whether bone meal would do something to this block (server side). */
    static boolean validBonemealTarget(BonemealableBlock block, LevelReader level, BlockPos pos, BlockState state) {
        return block.isValidBonemealTarget(level, pos, state, false);
    }

    /** The only player a dropped item may be picked up by (thrown by /give or a mod to someone), or null for anyone. */
    static UUID pickupTarget(ItemEntity item) { return ((ItemEntityAccessor) item).mcbot$target(); }

    /** The packet a client sends to use the item in a hand (right-click in the air); 1.20.1 uses the body's own facing. */
    static ServerboundUseItemPacket useItemPacket(InteractionHand hand, int sequence, float yRot, float xRot) {
        return new ServerboundUseItemPacket(hand, sequence);
    }

    /** A compressed NBT file such as a player save, without a size limit. */
    static CompoundTag readCompressedNbt(Path file) throws IOException { return NbtIo.readCompressed(file.toFile()); }

    /**
     * Whether the game is paused (a singleplayer world with its menu open). 1.20.1 keeps that flag on the client's
     * integrated server only, and pauses a world only while it is not opened to LAN, which HostingRules refuses anyway.
     */
    static boolean paused(MinecraftServer server) { return false; }

    /** Whether every player may use commands (a LAN world opened with cheats on). */
    static boolean commandsForAllPlayers(MinecraftServer server) { return server.getPlayerList().isAllowCheatsForAllPlayers(); }

    /** Held to something by a lead (only mobs before 1.21). */
    static boolean leashed(Entity entity) { return entity instanceof Mob mob && mob.isLeashed(); }

    /** A breeze (1.21): there is none in 1.20.1. */
    static boolean breeze(Entity entity) { return false; }

    /** A torch of any kind, standing or on a wall (TorchBlock is the base of every torch in 1.20.1). */
    static boolean torch(Block block) { return block instanceof TorchBlock; }

    /** A trial spawner or vault (1.21): there is none in 1.20.1. */
    static boolean trialBlock(Block block) { return false; }

    /** A resource id from "namespace:path"; throws on a malformed one (the constructor is removed only from 1.20.6 on). */
    @SuppressWarnings("removal")
    static ResourceLocation id(String id) { return new ResourceLocation(id); }

    /** A resource id from its two parts; throws on a malformed one. */
    static ResourceLocation id(String namespace, String path) { return ResourceLocation.fromNamespaceAndPath(namespace, path); }

    /** The loader's convention block tag for ores (Forge 1.20.1 uses forge:, not 1.21's shared c:). */
    static ResourceLocation oresTag() { return id("forge", "ores"); }

    /** The loader's convention block tag for stones (singular on Forge 1.20.1). */
    static ResourceLocation stonesTag() { return id("forge", "stone"); }

    /** Head, chest, legs or feet: not a hand. */
    static boolean armourSlot(EquipmentSlot slot) { return slot.getType() == EquipmentSlot.Type.ARMOR; }

    /** A block entity's data as a world save writes it. */
    static CompoundTag savedData(BlockEntity entity, Level level) { return entity.saveWithoutMetadata(); }

    /** A creeper's fuse length in ticks (private maxSwell; an accessor, as Forge runs with SRG field names). */
    static int creeperMaxSwell(Creeper creeper) { return Math.max(1, ((CreeperAccessor) creeper).mcbot$maxSwell()); }

    /** A creeper's explosion radius (private explosionRadius), uncharged. */
    static int creeperExplosionRadius(Creeper creeper) { return Math.max(1, ((CreeperAccessor) creeper).mcbot$explosionRadius()); }
}
