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

/** Entrée / sortie des régions (entry, exit, greeting, farewell). */
public class PlayerTracker {
    private static final class Track {
        String dim;
        Set<String> inside = new HashSet<>();
        Vec3 lastOk;
    }

    private static final Map<UUID, Track> TRACKS = new ConcurrentHashMap<>();
    // ------------------------------------------------------------------ tick joueur

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        int every = WGConfig.get(WGConfig.MOVE_CHECK_TICKS, 4);
        if (p.tickCount % every == 0) checkMove(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        TRACKS.remove(e.getEntity().getUUID());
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
}
