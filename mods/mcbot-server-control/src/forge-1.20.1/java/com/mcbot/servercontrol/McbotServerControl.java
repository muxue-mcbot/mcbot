package com.mcbot.servercontrol;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import java.io.IOException;

/**
 * Forge 1.20.1 entry point and event bridge (version folder forge-1.20.1): the only place that listens to Forge
 * events. Each listener hands plain values to the current {@link ServerController} (none between worlds) and cancels
 * when it refuses; priorities and receiving cancelled events follow the NeoForge 1.21.1 bridge. Where Forge 1.20.1
 * differs: the pickup before-event can be cancelled (that is how a mod stops the vanilla pickup), the after-event gives
 * only the picked-up part, the damage event comes before the damage is applied, "about to be hurt" is LivingAttackEvent,
 * and the sweep has no event (versionmixin.PlayerSweepMixin).
 */
@Mod("mcbot_server_control")
public final class McbotServerControl {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private ServerController controller;
    private LocalHttpBridge bridge;
    private CommandFileFixture fixture;
    static { com.mcbot.servercontrol.platform.LoaderPlatform.install(ForgePlatform.INSTANCE); }
    public McbotServerControl() {
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(this::started);
        bus.addListener(this::stopping);
        bus.addListener(this::beforeTick);
        bus.addListener(EventPriority.LOWEST,this::chat);
        bus.addListener(EventPriority.LOWEST,this::pickup);
        bus.addListener(EventPriority.HIGHEST,true,EntityItemPickupEvent.class,event->pickupPre(event,true));
        bus.addListener(EventPriority.LOWEST,true,EntityItemPickupEvent.class,event->pickupPre(event,false));
        bus.addListener(EventPriority.LOWEST,this::foodFinish);
        bus.addListener(EventPriority.LOWEST,this::damage);
        bus.addListener(EventPriority.LOWEST,true,this::attackGuard);
        bus.addListener(EventPriority.LOWEST,true,this::incomingDamageGuard);
        bus.addListener(EventPriority.HIGHEST,this::trampleGuard);
        bus.addListener(EventPriority.HIGHEST,this::friendlyFireGuard);
        bus.addListener(EventPriority.HIGHEST,this::projectileMark);
        bus.addListener(EventPriority.LOWEST,this::death);
        bus.addListener(EventPriority.LOWEST,this::drops);
        bus.addListener(this::validationBreak);
        bus.addListener(this::validationPlace);
        bus.addListener(this::validationRightClick);
        bus.addListener(EventPriority.NORMAL,false,RegisterCommandsEvent.class,event->RespawnValidationFixture.register(event.getDispatcher()));
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.Clone.class,event->RespawnValidationFixture.cloned(event.getEntity(),event.getOriginal(),event.isWasDeath()));
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.PlayerRespawnEvent.class,event->RespawnValidationFixture.respawned(event.getEntity(),event.isEndConquered()));
    }
    private void started(ServerStartedEvent event) {
        var directory=FMLPaths.CONFIGDIR.get().resolve("mcbot-server-control");
        try {
            var server=event.getServer();
            ServerConfig loaded=ServerConfig.load(directory,server.isDedicatedServer());
            ServerConfig config=loaded.withWorldId(HostingRules.worldId(loaded.worldId(),server.isDedicatedServer(),server.getWorldPath(LevelResource.ROOT)));
            // Add-on registration closes here; JSON interactions are read from config/mcbot-server-control/interactions.
            var adapters=ModAdapters.load(directory);
            for(String problem:adapters.problems()) LOGGER.warn("MCBOT adapter: {}",problem);
            LOGGER.info("MCBOT adapters: containers {}, interactions {}, workstations {}, generic item handlers {}",adapters.containers().stream().map(a->a.id()).toList(),
                ItemInteractions.ids(ItemInteractions.installed()),ModAdapters.workstationIds(),ModAdapters.itemHandlerMods());
            controller=new ServerController(event.getServer(),config);
            bridge=new LocalHttpBridge(directory,config,event.getServer()::execute,controller::call);
            fixture=CommandFileFixture.start(server);
        } catch(java.net.BindException e) {
            // Another world (a singleplayer client with this mod, a second server) already holds the port:
            // the game keeps running without local control rather than refusing to start.
            if(controller!=null) controller.close(); controller=null;
            LOGGER.error("MCBOT local server control is off: port in use, set another port in config/mcbot-server-control/server.json ({})",e.getMessage());
        } catch(IOException|RuntimeException e) {
            controller=null;
            throw new IllegalStateException("MCBOT local server control could not start (check server.json or port)",e);
        }
    }
    private void beforeTick(TickEvent.ServerTickEvent event) { if(controller!=null&&event.phase==TickEvent.Phase.START) controller.beforeServerTick(); }
    private void chat(ServerChatEvent event) {
        if(controller!=null&&!ForgePlatform.INSTANCE.ownChat(event)&&!event.isCanceled()) controller.receiveChat(event.getUsername(),event.getMessage().getString());
    }
    // Cancelling this event is how a mod (a backpack's pickup upgrade) stops the vanilla pickup, so both calls receive cancelled events.
    private void pickupPre(EntityItemPickupEvent event,boolean first) {
        if(controller!=null) controller.receivePickupPre(event.getEntity(),event.getItem(),event,first,event.isCanceled());
    }
    // Forge gives the picked-up part; the stack before is that plus what is left on the ground.
    private void pickup(PlayerEvent.ItemPickupEvent event) {
        // Nothing picked up (another mod answered ALLOW: the item is taken without entering the inventory); picked is then
        // ItemStack.EMPTY, whose count must not be set.
        if(controller==null||event.getStack().isEmpty()) return;
        ItemStack picked=event.getStack(),left=event.getOriginalEntity().getItem(),original=picked.copy();
        original.setCount(picked.getCount()+left.getCount());
        controller.receivePickup(event.getEntity(),event.getOriginalEntity(),original,left);
    }
    // Forge's event has no hand; the entity still holds its use (stopUsingItem comes after the event).
    private void foodFinish(LivingEntityUseItemEvent.Finish event) {
        if(controller!=null) controller.receiveFoodFinish(event.getEntity(),event.getEntity().getUsedItemHand(),event.getItem(),event.getResultStack());
    }
    private void damage(LivingDamageEvent event) { if(controller!=null) controller.receiveDamage(event.getSource(),event.getEntity(),event.getAmount()); }
    private void attackGuard(AttackEntityEvent event) {
        if(controller!=null&&SurvivalActions.refusesNativeAttack(event.getEntity(),event.getTarget())) event.setCanceled(true);
    }
    private void incomingDamageGuard(LivingAttackEvent event) {
        if(controller!=null&&SurvivalActions.refusesNativeIncomingDamage(event.getSource(),event.getEntity())) event.setCanceled(true);
    }
    private void trampleGuard(BlockEvent.FarmlandTrampleEvent event) { if(controller!=null&&controller.refusesTrample(event.getEntity())) event.setCanceled(true); }
    private void friendlyFireGuard(LivingAttackEvent event) {
        if(controller!=null&&controller.refusesFriendlyFire(event.getSource(),event.getEntity())) event.setCanceled(true);
    }
    private void projectileMark(EntityJoinLevelEvent event) { if(controller!=null&&!event.getLevel().isClientSide()) controller.markBodyProjectile(event.getEntity()); }
    private void death(LivingDeathEvent event) { if(controller!=null) controller.recordDeath(event.getEntity(),event.getSource()); }
    private void drops(LivingDropsEvent event) { if(controller!=null) controller.recordDrops(event.getEntity(),event.getDrops()); }
    private void validationBreak(BlockEvent.BreakEvent event) {
        if(controller!=null&&controller.validationProtection().refusesBreak(event.getPlayer(),event.getPos(),event.getLevel())) event.setCanceled(true);
    }
    private void validationPlace(BlockEvent.EntityPlaceEvent event) {
        if(controller!=null&&controller.validationProtection().refusesPlace(event.getEntity(),event.getPos(),event.getLevel())) event.setCanceled(true);
    }
    private void validationRightClick(PlayerInteractEvent.RightClickBlock event) {
        if(controller!=null&&controller.validationProtection().refusesRightClick(event.getEntity(),event.getPos(),event.getFace(),event.getLevel())) event.setCanceled(true);
    }
    private void stopping(ServerStoppingEvent event) {
        if(fixture!=null) fixture.close(); fixture=null;
        if(bridge!=null) bridge.close(); bridge=null;
        if(controller!=null) controller.close(); controller=null;
    }
}
