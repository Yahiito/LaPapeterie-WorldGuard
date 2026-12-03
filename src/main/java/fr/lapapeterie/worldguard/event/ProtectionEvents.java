package fr.lapapeterie.worldguard.event;

import fr.lapapeterie.worldguard.compat.Attribution;
import fr.lapapeterie.worldguard.compat.Context;
import fr.lapapeterie.worldguard.region.*;
import fr.lapapeterie.worldguard.util.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.CommandEvent;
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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.Locale;

/** Toutes les protections qui passent par les événements Forge. */
public class ProtectionEvents {

    private static boolean server(Level l) {
        return l != null && !l.isClientSide && RegionManager.protects(l);
    }

    // ------------------------------------------------------------------ filet de sécurité

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.START) Context.reset();
    }

    // ------------------------------------------------------------------ blocs

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        Player pl = e.getPlayer();
        if (!(pl instanceof ServerPlayer p)) return;
        BlockPos pos = e.getPos();
        boolean ok;
        if (p instanceof FakePlayer) {
            // Machine d'un mod (foreuse, déployeur...) : règles du mod.
            String mod = Attribution.current(null);
            ok = Protection.natural(l, pos, Flags.modChain(mod, "grief"));
        } else {
            ok = Protection.player(p, l, pos, true, Flags.modChain(Attribution.ns(e.getState().getBlock()), "break", "block-break", "build"));
            if (!ok) Msg.deny(p, "Vous ne pouvez pas casser ce bloc ici.");
        }
        if (!ok) e.setCanceled(true);
        else if (!Protection.natural(l, pos, "exp-drops")) e.setExpToDrop(0);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        BlockState st = e.getPlacedBlock();
        Entity ent = e.getEntity();
        BlockPos pos = e.getPos();
        boolean ok;
        if (ent instanceof ServerPlayer p && !(p instanceof FakePlayer)) {
            String[] chain = st.getBlock() instanceof BaseFireBlock
                    ? new String[]{"lighter", "block-place", "build"}
                    : Flags.modChain(Attribution.ns(st.getBlock()), "place", "block-place", "build");
            ok = Protection.player(p, l, pos, true, chain);
            if (!ok) Msg.deny(p, "Vous ne pouvez pas poser de bloc ici.");
        } else if (ent instanceof EnderMan) {
            ok = Protection.natural(l, pos, "enderman-grief", "mob-grief");
        } else {
            String mod = ent instanceof FakePlayer ? Attribution.current(null) : Attribution.current(ent);
            ok = Protection.natural(l, pos, Flags.modChain(mod, "grief", ent != null && !(ent instanceof Player) ? "mob-grief" : "*:grief"));
        }
        if (!ok) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        Level l = e.getLevel();
        BlockPos pos = e.getPos();
        RegionSet set = RegionManager.at(l, pos);
        if (set.isEmpty()) return;
        BlockState st = l.getBlockState(pos);
        BlockEntity be = l.getBlockEntity(pos);
        boolean container = be instanceof Container
                || (be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent());
        String[] chain = Flags.modChain(Attribution.ns(st.getBlock()), "interact",
                container ? "chest-access" : "use", "interact", "build");
        if (!Protection.player(p, set, true, chain)) {
            e.setUseBlock(Event.Result.DENY);
            // Sans pouvoir utiliser le bloc, on peut encore poser un bloc contre (vérifié par onPlace).
            if (!(e.getItemStack().getItem() instanceof net.minecraft.world.item.BlockItem)) {
                Msg.deny(p, container ? "Vous ne pouvez pas ouvrir ça ici." : "Vous ne pouvez pas utiliser ce bloc ici.");
            }
        }
        String itemMod = Attribution.ns(e.getItemStack().getItem());
        if (itemMod != null && !Protection.player(p, set, false, Flags.modChain(itemMod, "use"))) {
            e.setUseItem(Event.Result.DENY);
            Msg.deny(p, "Vous ne pouvez pas utiliser cet objet ici.");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        String itemMod = Attribution.ns(e.getItemStack().getItem());
        if (itemMod == null) return;
        if (!Protection.player(p, e.getLevel(), p.blockPosition(), false, Flags.modChain(itemMod, "use"))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            Msg.deny(p, "Vous ne pouvez pas utiliser cet objet ici.");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onFluidPlace(BlockEvent.FluidPlaceBlockEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        if (e.getNewState().getBlock() instanceof BaseFireBlock && !Protection.natural(l, e.getPos(), "lava-fire", "fire-spread")) {
            e.setNewState(e.getOriginalState());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onTrample(BlockEvent.FarmlandTrampleEvent e) {
        if (!(e.getLevel() instanceof Level l) || !server(l)) return;
        boolean ok = e.getEntity() instanceof ServerPlayer p
                ? Protection.player(p, l, e.getPos(), true, "block-break", "build")
                : Protection.natural(l, e.getPos(), Flags.modChain(Attribution.ns(e.getEntity()), "grief", "mob-grief"));
        if (!ok) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMobGrief(EntityMobGriefingEvent e) {
        Entity ent = e.getEntity();
        if (ent == null || !server(ent.level())) return;
        String[] chain = ent instanceof EnderMan
                ? new String[]{"enderman-grief", "mob-grief"}
                : Flags.modChain(Attribution.ns(ent), "grief", "mob-grief");
        if (!Protection.natural(ent.level(), ent.blockPosition(), chain)) e.setResult(Event.Result.DENY);
    }

    // ------------------------------------------------------------------ explosions

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onDetonate(ExplosionEvent.Detonate e) {
        Level l = e.getLevel();
        if (!server(l)) return;
        Entity src = e.getExplosion().getDirectSourceEntity();
        String type;
        if (src instanceof PrimedTnt || src instanceof MinecartTNT) type = "tnt";
        else if (src instanceof Creeper) type = "creeper-explosion";
        else type = "other-explosion";
        String mod = Attribution.ns(src);
        if (mod == null) mod = Attribution.current(null);
        String[] chain = Flags.modChain(mod, "grief", type);
        e.getAffectedBlocks().removeIf(pos -> !Protection.natural(l, pos, chain));
        e.getAffectedEntities().removeIf(ent -> {
            if (ent instanceof HangingEntity || ent instanceof ArmorStand) return !Protection.natural(l, ent.blockPosition(), chain);
            String ns = Attribution.ns(ent);
            if (ns != null) return !Protection.natural(l, ent.blockPosition(), Flags.modChain(ns, "damage"));
            if (ent instanceof ServerPlayer p) return isInvincible(p);
            return false;
        });
    }

    // ------------------------------------------------------------------ entités

    private static boolean isInvincible(ServerPlayer p) {
        Boolean b = Protection.test(RegionManager.at(p.level(), p.blockPosition()), "invincible", p);
        return b != null && b;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttackEntity(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        Entity t = e.getTarget();
        if (t instanceof LivingEntity && !(t instanceof ArmorStand)) return; // vu dans onLivingAttack
        if (!canPlayerHurt(p, t)) e.setCanceled(true);
    }

    /** Joueur → entité non vivante (ou support d'armure). */
    private static boolean canPlayerHurt(ServerPlayer p, Entity t) {
        Level l = p.level();
        BlockPos pos = t.blockPosition();
        String ns = Attribution.ns(t);
        boolean ok;
        String what;
        if (ns != null) {
            ok = Protection.player(p, l, pos, false, Flags.modChain(ns, "attack"));
            what = "frapper ça";
        } else if (t instanceof Boat || t instanceof AbstractMinecart) {
            ok = Protection.player(p, l, pos, true, "vehicle-destroy", "build");
            what = "casser ce véhicule";
        } else if (t instanceof HangingEntity || t instanceof ArmorStand) {
            ok = Protection.player(p, l, pos, true, "block-break", "build");
            what = "casser ça";
        } else {
            return true;
        }
        if (!ok) Msg.deny(p, "Vous ne pouvez pas " + what + " ici.");
        return ok;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingAttack(LivingAttackEvent e) {
        LivingEntity target = e.getEntity();
        if (!server(target.level())) return;
        Entity attacker = e.getSource().getEntity();
        Level l = target.level();
        if (target instanceof ServerPlayer tp) {
            if (isInvincible(tp)) {
                e.setCanceled(true);
                return;
            }
            if (e.getSource().is(DamageTypeTags.IS_FALL) && !Protection.player(tp, l, tp.blockPosition(), false, "fall-damage")) {
                e.setCanceled(true);
                return;
            }
            if (attacker instanceof ServerPlayer ap && ap != tp) {
                boolean ok = Protection.player(ap, l, ap.blockPosition(), false, "pvp")
                        && Protection.player(ap, l, tp.blockPosition(), false, "pvp");
                if (!ok) {
                    Msg.deny(ap, "Le combat entre joueurs est interdit ici.");
                    e.setCanceled(true);
                }
                return;
            }
            if (attacker instanceof Enemy && !Protection.natural(l, tp.blockPosition(), "mob-damage")) e.setCanceled(true);
            return;
        }
        if (attacker instanceof ServerPlayer ap) {
            String ns = Attribution.ns(target);
            boolean ok = true;
            if (ns != null) ok = Protection.player(ap, l, target.blockPosition(), false, Flags.modChain(ns, "attack"));
            else if (target instanceof ArmorStand) ok = canPlayerHurt(ap, target);
            else if (target instanceof Animal || target instanceof WaterAnimal)
                ok = Protection.player(ap, l, target.blockPosition(), true, "damage-animals", "build");
            if (!ok) {
                Msg.deny(ap, "Vous ne pouvez pas frapper ça ici.");
                e.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        if (!canInteract(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        if (!canInteract(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean canInteract(ServerPlayer p, Entity t) {
        Level l = p.level();
        String ns = Attribution.ns(t);
        boolean ok = true;
        if (ns != null) ok = Protection.player(p, l, t.blockPosition(), false, Flags.modChain(ns, "entity-interact"));
        else if (t instanceof HangingEntity || t instanceof ArmorStand) ok = Protection.player(p, l, t.blockPosition(), true, "interact", "build");
        if (!ok) Msg.deny(p, "Vous ne pouvez pas utiliser ça ici.");
        return ok;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMount(EntityMountEvent e) {
        if (!e.isMounting() || !(e.getEntityMounting() instanceof ServerPlayer p) || !server(e.getLevel())) return;
        Entity v = e.getEntityBeingMounted();
        if (v == null) return;
        String ns = Attribution.ns(v);
        boolean ok = ns != null
                ? Protection.player(p, e.getLevel(), v.blockPosition(), false, Flags.modChain(ns, "entity-interact"))
                : Protection.player(p, e.getLevel(), v.blockPosition(), false, "ride");
        if (!ok) {
            Msg.deny(p, "Vous ne pouvez pas monter ici.");
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !server(e.getLevel())) return;
        Entity ent = e.getEntity();
        if (ent instanceof Player) return;
        RegionSet set = RegionManager.at(e.getLevel(), ent.blockPosition());
        if (set.isEmpty()) return;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(ent.getType());
        if (id != null && listMatches(Protection.string(set, "deny-spawn", Context.player()), id)) {
            e.setCanceled(true);
            return;
        }
        String ns = Attribution.ns(ent);
        if (ns == null) return;
        ServerPlayer p = Context.player();
        boolean ok = p != null ? Protection.player(p, set, false, Flags.modChain(ns, "spawn"))
                : Protection.natural(set, Flags.modChain(ns, "spawn"));
        if (!ok) {
            if (p != null) Msg.deny(p, "Vous ne pouvez pas faire apparaître ça ici.");
            e.setCanceled(true);
        }
    }

    private static boolean listMatches(String list, ResourceLocation id) {
        if (list == null || list.isBlank()) return false;
        for (String s : list.split(",")) {
            s = s.trim().toLowerCase(Locale.ROOT);
            if (s.isEmpty()) continue;
            if (s.equals(id.toString()) || (!s.contains(":") && s.equals(id.getPath()))
                    || (s.endsWith(":*") && s.substring(0, s.length() - 2).equals(id.getNamespace()))) return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !server(l)) return;
        MobSpawnType t = e.getSpawnType();
        if (t != MobSpawnType.NATURAL && t != MobSpawnType.SPAWNER && t != MobSpawnType.CHUNK_GENERATION
                && t != MobSpawnType.STRUCTURE && t != MobSpawnType.PATROL && t != MobSpawnType.REINFORCEMENT
                && t != MobSpawnType.JOCKEY && t != MobSpawnType.EVENT) return;
        BlockPos pos = BlockPos.containing(e.getX(), e.getY(), e.getZ());
        if (!Protection.natural(l, pos, "mob-spawning")) e.setSpawnCancelled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onProjectile(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownPotion pot) || !server(pot.level())) return;
        if (pot.getOwner() instanceof ServerPlayer p) {
            if (!Protection.player(p, pot.level(), pot.blockPosition(), false, "potion-splash")) {
                Msg.deny(p, "Les potions jetables sont interdites ici.");
                e.setCanceled(true);
                pot.discard();
            }
        }
    }

    // ------------------------------------------------------------------ joueurs

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Protection.player(p, p.level(), p.blockPosition(), false, "item-drop")) {
            e.setCanceled(true);
            p.getInventory().add(e.getEntity().getItem().copy());
            p.inventoryMenu.broadcastChanges();
            Msg.deny(p, "Vous ne pouvez pas jeter d'objets ici.");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPickup(EntityItemPickupEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Protection.player(p, p.level(), e.getItem().blockPosition(), false, "item-pickup")) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onXp(LivingExperienceDropEvent e) {
        LivingEntity ent = e.getEntity();
        if (!server(ent.level())) return;
        if (!Protection.natural(ent.level(), ent.blockPosition(), "exp-drops")) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onSleep(PlayerSleepInBedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (!Protection.player(p, p.level(), e.getPos(), false, "sleep")) {
            e.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
            Msg.deny(p, "Vous ne pouvez pas dormir ici.");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPearl(EntityTeleportEvent.EnderPearl e) {
        ServerPlayer p = e.getPlayer();
        if (!server(p.level())) return;
        BlockPos to = BlockPos.containing(e.getTargetX(), e.getTargetY(), e.getTargetZ());
        if (!Protection.player(p, p.level(), p.blockPosition(), false, "enderpearl")
                || !Protection.player(p, p.level(), to, false, "enderpearl")) {
            Msg.deny(p, "Les perles de l'Ender sont interdites ici.");
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onChorus(EntityTeleportEvent.ChorusFruit e) {
        if (!(e.getEntityLiving() instanceof ServerPlayer p) || !server(p.level())) return;
        BlockPos to = BlockPos.containing(e.getTargetX(), e.getTargetY(), e.getTargetZ());
        if (!Protection.player(p, p.level(), p.blockPosition(), false, "chorus-fruit-teleport")
                || !Protection.player(p, p.level(), to, false, "chorus-fruit-teleport")) {
            Msg.deny(p, "La téléportation par chorus est interdite ici.");
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        if (!server(p.level())) return;
        if (!Protection.player(p, p.level(), p.blockPosition(), false, "send-chat")) {
            Msg.deny(p, "Vous ne pouvez pas parler ici.");
            e.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onCommand(CommandEvent e) {
        if (!(e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p) || !server(p.level())) return;
        if (fr.lapapeterie.worldguard.perm.Perms.bypassing(p)) return;
        String input = e.getParseResults().getReader().getString().trim();
        if (input.startsWith("/")) input = input.substring(1);
        String root = input.split(" ")[0].toLowerCase(Locale.ROOT);
        if (root.isEmpty() || root.equals("rg") || root.equals("region") || root.equals("regions")) return;
        RegionSet set = RegionManager.at(p.level(), p.blockPosition());
        if (set.isEmpty()) return;
        String blocked = Protection.string(set, "blocked-cmds", p);
        String allowed = Protection.string(set, "allowed-cmds", p);
        boolean deny = blocked != null && cmdIn(blocked, root);
        if (!deny && allowed != null && !allowed.isBlank() && !cmdIn(allowed, root)) deny = true;
        if (deny) {
            Msg.deny(p, "La commande /" + root + " est interdite ici.");
            e.setCanceled(true);
        }
    }

    private static boolean cmdIn(String list, String root) {
        return Arrays.stream(list.split(",")).map(s -> s.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""))
                .anyMatch(s -> s.equals(root) || s.equals("*"));
    }
}
