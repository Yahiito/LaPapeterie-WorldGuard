package fr.lapapeterie.worldguard.perm;

import fr.lapapeterie.worldguard.LaPapeterieWorldGuard;
import fr.lapapeterie.worldguard.config.WGConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Permissions. Si La Papeterie - EssentialsX est installé, on utilise ses rôles (Perms.has / Roles.rolesOf),
 * sinon les opérateurs (niveau 2+) ont tout et les autres joueurs rien.
 */
public final class Perms {
    private static Method essHas;
    private static Method essRolesOf;
    private static final Set<UUID> BYPASS_ON = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> BYPASS_OFF = ConcurrentHashMap.newKeySet();

    private Perms() {}

    public static void init() {
        essHas = null;
        essRolesOf = null;
        if (!ModList.get().isLoaded("lapapeterie_essentials")) return;
        try {
            Class<?> perms = Class.forName("fr.lapapeterie.essentials.perm.Perms");
            essHas = perms.getMethod("has", ServerPlayer.class, String.class);
            Class<?> roles = Class.forName("fr.lapapeterie.essentials.perm.Roles");
            essRolesOf = roles.getMethod("rolesOf", UUID.class);
            LaPapeterieWorldGuard.LOGGER.info("La Papeterie - EssentialsX détecté : ses rôles et permissions sont utilisés.");
        } catch (Exception e) {
            LaPapeterieWorldGuard.LOGGER.warn("EssentialsX présent mais incompatible, permissions par niveau d'opérateur.", e);
            essHas = null;
            essRolesOf = null;
        }
    }

    public static boolean essentials() {
        return essHas != null;
    }

    public static boolean has(ServerPlayer p, String node) {
        if (p instanceof FakePlayer) return false;
        if (essHas != null) {
            try {
                return (boolean) essHas.invoke(null, p, node);
            } catch (Exception e) {
                LaPapeterieWorldGuard.LOGGER.error("Erreur EssentialsX ({})", node, e);
            }
        }
        return WGConfig.get(WGConfig.OPS_ALL_PERMISSIONS, true) && p.hasPermissions(2);
    }

    /** Console, blocs de commande : tout. */
    public static boolean has(CommandSourceStack src, String node) {
        if (src.getEntity() instanceof ServerPlayer p) return has(p, node);
        return src.hasPermission(2);
    }

    @SuppressWarnings("unchecked")
    public static List<String> roles(UUID id) {
        if (essRolesOf == null) return List.of();
        try {
            Object r = essRolesOf.invoke(null, id);
            return r instanceof List<?> l ? (List<String>) l : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    // ------------------------------------------------------------------ bypass

    public static boolean bypassing(ServerPlayer p) {
        if (p == null || p instanceof FakePlayer) return false;
        UUID id = p.getUUID();
        boolean on = BYPASS_ON.contains(id) || (!BYPASS_OFF.contains(id) && WGConfig.get(WGConfig.BYPASS_DEFAULT, false));
        return on && has(p, "worldguard.bypass");
    }

    /** Inverse le mode bypass ; renvoie le nouvel état. */
    public static boolean toggleBypass(ServerPlayer p) {
        boolean now = !bypassing(p);
        UUID id = p.getUUID();
        BYPASS_ON.remove(id);
        BYPASS_OFF.remove(id);
        (now ? BYPASS_ON : BYPASS_OFF).add(id);
        return now;
    }
}
