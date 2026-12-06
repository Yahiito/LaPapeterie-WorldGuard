package fr.lapapeterie.worldguard.event;

import fr.lapapeterie.worldguard.Platform;
import fr.lapapeterie.worldguard.compat.Attribution;
import fr.lapapeterie.worldguard.compat.Context;
import fr.lapapeterie.worldguard.perm.Perms;
import fr.lapapeterie.worldguard.region.Flags;
import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.RegionManager;
import fr.lapapeterie.worldguard.region.RegionSet;
import fr.lapapeterie.worldguard.util.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Décisions de protection communes à Forge et Fabric. Chaque loader branche ses événements (ou mixins) dessus.
 * Toutes les méthodes « may… » renvoient true si l'action est permise (et préviennent le joueur sinon).
 */
public final class Guards {
    private Guards() {}

    public static boolean server(Level l) {
        return l != null && !l.isClientSide && RegionManager.protects(l);
    }

    // ------------------------------------------------------------------ blocs

    public static boolean mayBreak(ServerPlayer p, Level l, BlockPos pos, BlockState state) {
        if (Platform.get().isFake(p)) {
            // Machine d'un mod (foreuse, déployeur...) : règles du mod.
            return Protection.natural(l, pos, Flags.modChain(Attribution.current(null), "grief"));
        }
        boolean ok = Protection.player(p, l, pos, true, Flags.modChain(Attribution.ns(state.getBlock()), "break", "block-break", "build"));
        if (!ok) Msg.deny(p, "Vous ne pouvez pas casser ce bloc ici.");
        return ok;
    }

    public static boolean expDrops(Level l, BlockPos pos) {
        return Protection.natural(l, pos, "exp-drops");
    }

    public static boolean mayPlace(@Nullable Entity ent, Level l, BlockPos pos, BlockState st) {
        boolean ok;
        if (ent instanceof ServerPlayer p && !Platform.get().isFake(p)) {
            String[] chain = st.getBlock() instanceof BaseFireBlock
                    ? new String[]{"lighter", "block-place", "build"}
                    : Flags.modChain(Attribution.ns(st.getBlock()), "place", "block-place", "build");
            ok = Protection.player(p, l, pos, true, chain);
            if (!ok) Msg.deny(p, "Vous ne pouvez pas poser de bloc ici.");
        } else if (ent instanceof EnderMan) {
            ok = Protection.natural(l, pos, "enderman-grief", "mob-grief");
        } else {
            String mod = Platform.get().isFake(ent) ? Attribution.current(null) : Attribution.current(ent);
            ok = Protection.natural(l, pos, Flags.modChain(mod, "grief", ent != null && !(ent instanceof Player) ? "mob-grief" : "*:grief"));
        }
        return ok;
    }

    /** Résultat d'un clic droit sur un bloc. */
    public record Use(boolean block, boolean item) {
        public static final Use OK = new Use(true, true);
    }

    public static Use useBlock(ServerPlayer p, Level l, BlockPos pos, ItemStack stack, BooleanSupplier isContainer) {
        RegionSet set = RegionManager.at(l, pos);
        if (set.isEmpty()) return Use.OK;
        BlockState st = l.getBlockState(pos);
        boolean container = isContainer.getAsBoolean();
        boolean block = true, item = true;
        String[] chain = Flags.modChain(Attribution.ns(st.getBlock()), "interact",
                container ? "chest-access" : "use", "interact", "build");
        if (!Protection.player(p, set, true, chain)) {
            block = false;
            // Sans pouvoir utiliser le bloc, on peut encore poser un bloc contre (vérifié à la pose).
            if (!(stack.getItem() instanceof BlockItem)) {
                Msg.deny(p, container ? "Vous ne pouvez pas ouvrir ça ici." : "Vous ne pouvez pas utiliser ce bloc ici.");
            }
        }
        String itemMod = Attribution.ns(stack.getItem());
        if (itemMod != null && !Protection.player(p, set, false, Flags.modChain(itemMod, "use"))) {
            item = false;
            Msg.deny(p, "Vous ne pouvez pas utiliser cet objet ici.");
        }
        return new Use(block, item);
    }

    public static boolean useItem(ServerPlayer p, Level l, ItemStack stack) {
        String itemMod = Attribution.ns(stack.getItem());
        if (itemMod == null) return true;
        if (Protection.player(p, l, p.blockPosition(), false, Flags.modChain(itemMod, "use"))) return true;
        Msg.deny(p, "Vous ne pouvez pas utiliser cet objet ici.");
        return false;
    }

    /** Le feu allumé par la lave. */
    public static boolean lavaFire(Level l, BlockPos pos) {
        return Protection.natural(l, pos, "lava-fire", "fire-spread");
    }

    public static boolean mayTrample(Entity ent, Level l, BlockPos pos) {
        return ent instanceof ServerPlayer p
                ? Protection.player(p, l, pos, true, "block-break", "build")
                : Protection.natural(l, pos, Flags.modChain(Attribution.ns(ent), "grief", "mob-grief"));
    }

    public static boolean mobGrief(Entity ent) {
        String[] chain = ent instanceof EnderMan
                ? new String[]{"enderman-grief", "mob-grief"}
                : Flags.modChain(Attribution.ns(ent), "grief", "mob-grief");
        return Protection.natural(ent.level(), ent.blockPosition(), chain);
    }

    // ------------------------------------------------------------------ explosions

    /** Retire des listes les blocs et entités protégés. */
    public static void explosion(Level l, Explosion ex, List<BlockPos> blocks, @Nullable List<Entity> entities) {
        Entity src = ex.getDirectSourceEntity();
        String type;
        if (src instanceof PrimedTnt || src instanceof MinecartTNT) type = "tnt";
        else if (src instanceof Creeper) type = "creeper-explosion";
        else type = "other-explosion";
        String mod = Attribution.ns(src);
        if (mod == null) mod = Attribution.current(null);
        String[] chain = Flags.modChain(mod, "grief", type);
        blocks.removeIf(pos -> !Protection.natural(l, pos, chain));
        if (entities == null) return;
        entities.removeIf(ent -> {
            if (ent instanceof HangingEntity || ent instanceof ArmorStand) return !Protection.natural(l, ent.blockPosition(), chain);
            String ns = Attribution.ns(ent);
            if (ns != null) return !Protection.natural(l, ent.blockPosition(), Flags.modChain(ns, "damage"));
            if (ent instanceof ServerPlayer p) return isInvincible(p);
            return false;
        });
    }

    // ------------------------------------------------------------------ entités

    public static boolean isInvincible(ServerPlayer p) {
        Boolean b = Protection.test(RegionManager.at(p.level(), p.blockPosition()), "invincible", p);
        return b != null && b;
    }

    /** Joueur qui frappe une entité. Les entités vivantes (sauf supports d'armure) passent par {@link #mayDamage}. */
    public static boolean mayAttack(ServerPlayer p, Entity t) {
        if (t instanceof LivingEntity && !(t instanceof ArmorStand)) return true;
        return canPlayerHurt(p, t);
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

    /** Dégâts reçus par une entité vivante. */
    public static boolean mayDamage(LivingEntity target, DamageSource source) {
        Entity attacker = source.getEntity();
        Level l = target.level();
        if (target instanceof ServerPlayer tp) {
            if (isInvincible(tp)) return false;
            if (source.is(DamageTypeTags.IS_FALL) && !Protection.player(tp, l, tp.blockPosition(), false, "fall-damage")) return false;
            if (attacker instanceof ServerPlayer ap && ap != tp) {
                boolean ok = Protection.player(ap, l, ap.blockPosition(), false, "pvp")
                        && Protection.player(ap, l, tp.blockPosition(), false, "pvp");
                if (!ok) Msg.deny(ap, "Le combat entre joueurs est interdit ici.");
                return ok;
            }
            return !(attacker instanceof Enemy) || Protection.natural(l, tp.blockPosition(), "mob-damage");
        }
        if (attacker instanceof ServerPlayer ap) {
            String ns = Attribution.ns(target);
            boolean ok = true;
            if (ns != null) ok = Protection.player(ap, l, target.blockPosition(), false, Flags.modChain(ns, "attack"));
            else if (target instanceof ArmorStand) ok = canPlayerHurt(ap, target);
            else if (target instanceof Animal || target instanceof WaterAnimal)
                ok = Protection.player(ap, l, target.blockPosition(), true, "damage-animals", "build");
            if (!ok) Msg.deny(ap, "Vous ne pouvez pas frapper ça ici.");
            return ok;
        }
        return true;
    }

    public static boolean mayInteract(ServerPlayer p, Entity t) {
        Level l = p.level();
        String ns = Attribution.ns(t);
        boolean ok = true;
        if (ns != null) ok = Protection.player(p, l, t.blockPosition(), false, Flags.modChain(ns, "entity-interact"));
        else if (t instanceof HangingEntity || t instanceof ArmorStand) ok = Protection.player(p, l, t.blockPosition(), true, "interact", "build");
        if (!ok) Msg.deny(p, "Vous ne pouvez pas utiliser ça ici.");
        return ok;
    }

    public static boolean mayMount(ServerPlayer p, Entity v) {
        String ns = Attribution.ns(v);
        boolean ok = ns != null
                ? Protection.player(p, v.level(), v.blockPosition(), false, Flags.modChain(ns, "entity-interact"))
                : Protection.player(p, v.level(), v.blockPosition(), false, "ride");
        if (!ok) Msg.deny(p, "Vous ne pouvez pas monter ici.");
        return ok;
    }

    /** Apparition d'une nouvelle entité (pas chargée depuis le disque). */
    public static boolean maySpawn(Level l, Entity ent) {
        if (ent instanceof Player) return true;
        RegionSet set = RegionManager.at(l, ent.blockPosition());
        if (set.isEmpty()) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(ent.getType());
        if (id != null && listMatches(Protection.string(set, "deny-spawn", Context.player()), id)) return false;
        String ns = Attribution.ns(ent);
        if (ns == null) return true;
        ServerPlayer p = Context.player();
        boolean ok = p != null ? Protection.player(p, set, false, Flags.modChain(ns, "spawn"))
                : Protection.natural(set, Flags.modChain(ns, "spawn"));
        if (!ok && p != null) Msg.deny(p, "Vous ne pouvez pas faire apparaître ça ici.");
        return ok;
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

    /** mob-spawning : apparitions naturelles, générateurs, structures, patrouilles... */
    public static boolean mobSpawning(Level l, BlockPos pos, MobSpawnType t) {
        if (t != MobSpawnType.NATURAL && t != MobSpawnType.SPAWNER && t != MobSpawnType.CHUNK_GENERATION
                && t != MobSpawnType.STRUCTURE && t != MobSpawnType.PATROL && t != MobSpawnType.REINFORCEMENT
                && t != MobSpawnType.JOCKEY && t != MobSpawnType.EVENT) return true;
        return Protection.natural(l, pos, "mob-spawning");
    }

    public static boolean potionSplash(ServerPlayer p, Level l, BlockPos pos) {
        if (Protection.player(p, l, pos, false, "potion-splash")) return true;
        Msg.deny(p, "Les potions jetables sont interdites ici.");
        return false;
    }

    // ------------------------------------------------------------------ joueurs

    public static boolean mayDrop(ServerPlayer p) {
        if (Protection.player(p, p.level(), p.blockPosition(), false, "item-drop")) return true;
        Msg.deny(p, "Vous ne pouvez pas jeter d'objets ici.");
        return false;
    }

    public static boolean mayPickup(ServerPlayer p, BlockPos itemPos) {
        return Protection.player(p, p.level(), itemPos, false, "item-pickup");
    }

    public static boolean maySleep(ServerPlayer p, BlockPos bed) {
        if (Protection.player(p, p.level(), bed, false, "sleep")) return true;
        Msg.deny(p, "Vous ne pouvez pas dormir ici.");
        return false;
    }

    public static boolean mayPearl(ServerPlayer p, BlockPos to) {
        if (Protection.player(p, p.level(), p.blockPosition(), false, "enderpearl")
                && Protection.player(p, p.level(), to, false, "enderpearl")) return true;
        Msg.deny(p, "Les perles de l'Ender sont interdites ici.");
        return false;
    }

    public static boolean mayChorus(ServerPlayer p, BlockPos to) {
        if (Protection.player(p, p.level(), p.blockPosition(), false, "chorus-fruit-teleport")
                && Protection.player(p, p.level(), to, false, "chorus-fruit-teleport")) return true;
        Msg.deny(p, "La téléportation par chorus est interdite ici.");
        return false;
    }

    public static boolean mayChat(ServerPlayer p) {
        if (Protection.player(p, p.level(), p.blockPosition(), false, "send-chat")) return true;
        Msg.deny(p, "Vous ne pouvez pas parler ici.");
        return false;
    }

    /** blocked-cmds / allowed-cmds. input = la commande tapée, avec ou sans « / ». */
    public static boolean mayCommand(ServerPlayer p, String input) {
        if (Perms.bypassing(p)) return true;
        input = input.trim();
        if (input.startsWith("/")) input = input.substring(1);
        String root = input.split(" ")[0].toLowerCase(Locale.ROOT);
        if (root.isEmpty() || root.equals("rg") || root.equals("region") || root.equals("regions")) return true;
        RegionSet set = RegionManager.at(p.level(), p.blockPosition());
        if (set.isEmpty()) return true;
        String blocked = Protection.string(set, "blocked-cmds", p);
        String allowed = Protection.string(set, "allowed-cmds", p);
        boolean deny = blocked != null && cmdIn(blocked, root);
        if (!deny && allowed != null && !allowed.isBlank() && !cmdIn(allowed, root)) deny = true;
        if (deny) Msg.deny(p, "La commande /" + root + " est interdite ici.");
        return !deny;
    }

    private static boolean cmdIn(String list, String root) {
        return Arrays.stream(list.split(",")).map(s -> s.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""))
                .anyMatch(s -> s.equals(root) || s.equals("*"));
    }
}
