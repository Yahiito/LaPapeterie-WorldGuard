package fr.lapapeterie.worldguard.event;

import fr.lapapeterie.worldguard.config.WGConfig;
import fr.lapapeterie.worldguard.perm.Perms;
import fr.lapapeterie.worldguard.region.*;
import fr.lapapeterie.worldguard.util.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Baguette de sélection, affichage de la sélection, entrée / sortie des régions (entry, exit, greeting, farewell). */
public class PlayerTracker {
    private static final class Track {
        String dim;
        Set<String> inside = new HashSet<>();
        Vec3 lastOk;
    }

    private static final Map<UUID, Track> TRACKS = new ConcurrentHashMap<>();
    private static final net.minecraft.core.particles.DustParticleOptions DUST_1 =
            new net.minecraft.core.particles.DustParticleOptions(new Vector3f(1f, 0.35f, 0.1f), 1.0f);
    private static final net.minecraft.core.particles.DustParticleOptions DUST_2 =
            new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.2f, 0.8f, 1f), 1.0f);

    public static boolean isWand(ItemStack s) {
        if (s.isEmpty()) return false;
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.toString().equals(WGConfig.get(WGConfig.WAND_ITEM, "minecraft:wooden_axe"));
    }

    // ------------------------------------------------------------------ baguette

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !isWand(e.getItemStack())) return;
        if (!Perms.has(p, "worldguard.wand")) return;
        e.setCanceled(true);
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        select(p, true, e.getPos());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !isWand(e.getItemStack())) return;
        if (!Perms.has(p, "worldguard.wand")) return;
        e.setCanceled(true);
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        select(p, false, e.getPos());
    }

    public static void select(ServerPlayer p, boolean first, BlockPos pos) {
        Selection s = Selection.of(p.getUUID());
        s.set(p.level().dimension(), first, pos);
        String msg = "Point " + (first ? 1 : 2) + " : " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        if (s.complete()) msg += " (" + s.volume() + " blocs)";
        p.sendSystemMessage(Msg.info(msg));
    }

    // ------------------------------------------------------------------ tick joueur

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        int every = WGConfig.get(WGConfig.MOVE_CHECK_TICKS, 4);
        if (p.tickCount % every == 0) checkMove(p);
        if (p.tickCount % 10 == 0 && WGConfig.get(WGConfig.SHOW_SELECTION, true)
                && (isWand(p.getMainHandItem()) || isWand(p.getOffhandItem()))) showSelection(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        TRACKS.remove(e.getEntity().getUUID());
        Selection.clear(e.getEntity().getUUID());
    }

    private static void checkMove(ServerPlayer p) {
        Track t = TRACKS.computeIfAbsent(p.getUUID(), k -> new Track());
        String dim = RegionManager.key(p.level());
        RegionSet set = RegionManager.at(p.level(), p.blockPosition());
        Set<String> now = new HashSet<>();
        for (Region r : set.regions()) now.add(r.id);
        if (!dim.equals(t.dim)) {
            // Changement de dimension (ou connexion) : pas de blocage, juste l'état courant.
            t.dim = dim;
            t.inside = now;
            t.lastOk = p.position();
            return;
        }
        if (now.equals(t.inside)) {
            t.lastOk = p.position();
            return;
        }
        boolean bypass = Perms.bypassing(p);
        Set<String> entered = new HashSet<>(now);
        entered.removeAll(t.inside);
        Set<String> left = new HashSet<>(t.inside);
        left.removeAll(now);

        if (!bypass) {
            if (!entered.isEmpty()) {
                Boolean entry = Protection.test(set, "entry", p);
                if (entry != null && !entry) {
                    pushBack(p, t, "Vous ne pouvez pas entrer dans cette région.");
                    return;
                }
            }
            if (!left.isEmpty()) {
                RegionSet old = oldSet(p, t);
                Boolean exit = Protection.test(old, "exit", p);
                if (exit != null && !exit) {
                    pushBack(p, t, "Vous ne pouvez pas sortir de cette région.");
                    return;
                }
            }
        }

        for (String id : left) {
            Region r = RegionManager.get(p.level(), id);
            String m = r == null ? null : flagString(r, "farewell", p);
            if (m != null && !m.isBlank()) p.sendSystemMessage(Component.literal(Msg.colors(m)));
        }
        for (Region r : set.regions()) {
            if (!entered.contains(r.id)) continue;
            String m = flagString(r, "greeting", p);
            if (m != null && !m.isBlank()) p.sendSystemMessage(Component.literal(Msg.colors(m)));
        }
        t.inside = now;
        t.lastOk = p.position();
    }

    private static String flagString(Region r, String flag, ServerPlayer p) {
        Region.FlagValue v = r.flags.get(flag);
        if (v == null) return null;
        RegionSet one = new RegionSet(List.of(r), null);
        return Protection.string(one, flag, p);
    }

    private static RegionSet oldSet(ServerPlayer p, Track t) {
        if (t.lastOk == null) return RegionSet.EMPTY;
        return RegionManager.at(p.level(), BlockPos.containing(t.lastOk));
    }

    private static void pushBack(ServerPlayer p, Track t, String msg) {
        Msg.deny(p, msg);
        Vec3 to = t.lastOk != null ? t.lastOk : p.position();
        Entity vehicle = p.getVehicle();
        if (vehicle != null) {
            // Véhicule (vanilla ou d'un mod) : le joueur descend, le véhicule reste à la frontière.
            p.stopRiding();
        }
        p.teleportTo((ServerLevel) p.level(), to.x, to.y, to.z, p.getYRot(), p.getXRot());
    }

    // ------------------------------------------------------------------ affichage de la sélection

    private static void showSelection(ServerPlayer p) {
        Selection s = Selection.of(p.getUUID());
        if (s.dim == null || !s.dim.equals(p.level().dimension())) return;
        ServerLevel l = (ServerLevel) p.level();
        if (s.pos1 != null) cube(p, l, s.pos1, s.pos1, DUST_1, 4);
        if (s.pos2 != null) cube(p, l, s.pos2, s.pos2, DUST_2, 4);
        if (s.complete()) {
            BlockPos a = new BlockPos(Math.min(s.pos1.getX(), s.pos2.getX()), Math.min(s.pos1.getY(), s.pos2.getY()), Math.min(s.pos1.getZ(), s.pos2.getZ()));
            BlockPos b = new BlockPos(Math.max(s.pos1.getX(), s.pos2.getX()), Math.max(s.pos1.getY(), s.pos2.getY()), Math.max(s.pos1.getZ(), s.pos2.getZ()));
            cube(p, l, a, b, DUST_1, 240);
        }
    }

    /** Arêtes d'un pavé, avec au plus ~maxPoints particules, envoyées à ce joueur seulement (et à portée). */
    private static void cube(ServerPlayer p, ServerLevel l, BlockPos a, BlockPos b,
                             net.minecraft.core.particles.ParticleOptions part, int maxPoints) {
        double x0 = a.getX(), y0 = a.getY(), z0 = a.getZ();
        double x1 = b.getX() + 1, y1 = b.getY() + 1, z1 = b.getZ() + 1;
        double total = 4 * ((x1 - x0) + (y1 - y0) + (z1 - z0));
        double step = Math.max(0.5, total / maxPoints);
        double[][] edges = {
                {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
                {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
                {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
        Vec3 eye = p.position();
        for (double[] e : edges) {
            double len = Math.sqrt(Math.pow(e[3] - e[0], 2) + Math.pow(e[4] - e[1], 2) + Math.pow(e[5] - e[2], 2));
            int n = (int) Math.max(1, Math.ceil(len / step));
            for (int i = 0; i <= n; i++) {
                double f = (double) i / n;
                double x = e[0] + (e[3] - e[0]) * f, y = e[1] + (e[4] - e[1]) * f, z = e[2] + (e[5] - e[2]) * f;
                if (eye.distanceToSqr(x, y, z) > 96 * 96) continue;
                l.sendParticles(p, part, true, x, y, z, 1, 0, 0, 0, 0);
            }
        }
    }
}
