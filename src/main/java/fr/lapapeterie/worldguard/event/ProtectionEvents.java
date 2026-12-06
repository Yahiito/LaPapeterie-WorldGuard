package fr.lapapeterie.worldguard.event;

import fr.lapapeterie.worldguard.command.RegionCommands;
import fr.lapapeterie.worldguard.compat.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.Container;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import static fr.lapapeterie.worldguard.event.Guards.server;

/** Branche les événements Forge sur les protections communes ({@link Guards}). */
public class ProtectionEvents {

    // ------------------------------------------------------------------ cycle de vie

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        // Filet de sécurité.
        if (e.phase == TickEvent.Phase.START) Context.reset();
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent e) {
        RegionCommands.register(e.getDispatcher());
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p) PlayerTracker.tick(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        PlayerTracker.logout(e.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ blocs

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        if (!Guards.mayBreak(p, l, e.getPos(), e.getState())) e.setCanceled(true);
        else if (!Guards.expDrops(l, e.getPos())) e.setExpToDrop(0);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        if (!Guards.mayPlace(e.getEntity(), l, e.getPos(), e.getPlacedBlock())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        Guards.Use u = Guards.useBlock(p, e.getLevel(), e.getPos(), e.getItemStack(), () -> {
            BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
            return be instanceof Container || (be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent());
        });
        if (!u.block()) e.setUseBlock(Event.Result.DENY);
        if (!u.item()) e.setUseItem(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        if (!Guards.useItem(p, e.getLevel(), e.getItemStack())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onFluidPlace(BlockEvent.FluidPlaceBlockEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        if (e.getNewState().getBlock() instanceof BaseFireBlock && !Guards.lavaFire(l, e.getPos())) {
            e.setNewState(e.getOriginalState());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onTrample(BlockEvent.FarmlandTrampleEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        if (!Guards.mayTrample(e.getEntity(), l, e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMobGrief(EntityMobGriefingEvent e) {
        Entity ent = e.getEntity();
        if (ent == null || !server(ent.level())) return;
        if (!Guards.mobGrief(ent)) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onDetonate(ExplosionEvent.Detonate e) {
        if (!server(e.getLevel())) return;
        Guards.explosion(e.getLevel(), e.getExplosion(), e.getAffectedBlocks(), e.getAffectedEntities());
    }

    // ------------------------------------------------------------------ entités

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttackEntity(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.mayAttack(p, e.getTarget())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingAttack(LivingAttackEvent e) {
        if (!server(e.getEntity().level())) return;
        if (!Guards.mayDamage(e.getEntity(), e.getSource())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        if (!Guards.mayInteract(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        if (!Guards.mayInteract(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMount(EntityMountEvent e) {
        if (!e.isMounting() || !(e.getEntityMounting() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        Entity v = e.getEntityBeingMounted();
        if (v != null && !Guards.mayMount(p, v)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !server(e.getLevel())) return;
        if (!Guards.maySpawn(e.getLevel(), e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !server(l)) return;
        if (!Guards.mobSpawning(l, BlockPos.containing(e.getX(), e.getY(), e.getZ()), e.getSpawnType())) e.setSpawnCancelled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onProjectile(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownPotion pot) || !server(pot.level())) return;
        if (pot.getOwner() instanceof ServerPlayer p && !Guards.potionSplash(p, pot.level(), pot.blockPosition())) {
            e.setCanceled(true);
            pot.discard();
        }
    }

    // ------------------------------------------------------------------ joueurs

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.mayDrop(p)) {
            e.setCanceled(true);
            p.getInventory().add(e.getEntity().getItem().copy());
            p.inventoryMenu.broadcastChanges();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPickup(EntityItemPickupEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.mayPickup(p, e.getItem().blockPosition())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onXp(LivingExperienceDropEvent e) {
        if (!server(e.getEntity().level())) return;
        if (!Guards.expDrops(e.getEntity().level(), e.getEntity().blockPosition())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onSleep(PlayerSleepInBedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.maySleep(p, e.getPos())) e.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPearl(EntityTeleportEvent.EnderPearl e) {
        ServerPlayer p = e.getPlayer();
        if (!server(p.level())) return;
        if (!Guards.mayPearl(p, BlockPos.containing(e.getTargetX(), e.getTargetY(), e.getTargetZ()))) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onChorus(EntityTeleportEvent.ChorusFruit e) {
        if (!(e.getEntityLiving() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.mayChorus(p, BlockPos.containing(e.getTargetX(), e.getTargetY(), e.getTargetZ()))) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        if (server(p.level()) && !Guards.mayChat(p)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onCommand(CommandEvent e) {
        if (!(e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Guards.mayCommand(p, e.getParseResults().getReader().getString())) e.setCanceled(true);
    }
}
