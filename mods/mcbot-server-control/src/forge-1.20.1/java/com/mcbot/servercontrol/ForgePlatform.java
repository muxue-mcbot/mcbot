package com.mcbot.servercontrol;

import com.mcbot.servercontrol.platform.ItemSlots;
import com.mcbot.servercontrol.platform.LoaderPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;

/** Forge 1.20.1 side of {@link LoaderPlatform} (version folder forge-1.20.1). */
final class ForgePlatform implements LoaderPlatform {
    static final ForgePlatform INSTANCE=new ForgePlatform();
    /** The chat event the body itself is posting right now; the bridge's chat listener leaves it out. */
    private ServerChatEvent ownChat;
    private ForgePlatform() {}
    public String loader() {return "forge";}
    public String loaderModId() {return "forge";}
    public String modVersion(String modId) {
        ModList list=ModList.get();
        return list==null?"":list.getModContainerById(modId).map(c->c.getModInfo().getVersion().toString()).orElse("");
    }
    public int burnTime(ItemStack stack,RecipeType<?> type) {return stack.isEmpty()?0:ForgeHooks.getBurnTime(stack,type);}
    // Forge 1.20.1 offers item handlers on block entities only (NeoForge 1.21 asks the block too).
    public ItemSlots itemSlots(ServerLevel level,BlockPos position,BlockState state,BlockEntity entity,Direction side) {
        IItemHandler handler=entity==null?null:entity.getCapability(ForgeCapabilities.ITEM_HANDLER,side).resolve().orElse(null);
        return handler==null?null:new ItemSlots() {
            public int size() {return handler.getSlots();}
            public ItemStack get(int slot) {return handler.getStackInSlot(slot);}
            public int limit(int slot) {return handler.getSlotLimit(slot);}
            public boolean valid(int slot,ItemStack stack) {return handler.isItemValid(slot,stack);}
            public ItemStack insert(int slot,ItemStack stack,boolean simulate) {return handler.insertItem(slot,stack,simulate);}
            public ItemStack extract(int slot,int amount,boolean simulate) {return handler.extractItem(slot,amount,simulate);}
        };
    }
    // Same gates as a right-click on the block: spawn protection and world border, then the event protection mods cancel.
    public boolean mayUseBlock(ServerPlayer player,BlockHitResult hit) {
        if(!player.serverLevel().mayInteract(player,hit.getBlockPos())) return false;
        var event=ForgeHooks.onRightClickBlock(player,InteractionHand.MAIN_HAND,hit.getBlockPos(),hit);
        return !event.isCanceled()&&event.getUseBlock()!=Event.Result.DENY;
    }
    public Component chatAs(ServerPlayer player,String message) {
        ServerChatEvent event=new ServerChatEvent(player,message,Component.literal(message));
        ownChat=event;
        try { MinecraftForge.EVENT_BUS.post(event); }
        finally { ownChat=null; }
        return event.isCanceled()?null:event.getMessage();
    }
    boolean ownChat(ServerChatEvent event) {return event==ownChat;}
}
