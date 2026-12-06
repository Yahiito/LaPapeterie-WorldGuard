package fr.lapapeterie.worldguard.region;

import fr.lapapeterie.worldguard.perm.Perms;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import fr.lapapeterie.worldguard.Platform;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Locale;

/**
 * Évaluation des flags, à la manière de WorldGuard :
 * <ul>
 *   <li>on regarde les régions de la plus haute priorité qui définissent le flag (pour le groupe du joueur) ;
 *       parmi elles, « deny » l'emporte sur « allow » ; sinon on descend en priorité, puis la région globale ;</li>
 *   <li>on essaie les flags d'une chaîne dans l'ordre (ex. : mts:break → *:break → block-break → build) ;</li>
 *   <li>si aucun n'est défini et que l'action est « de construction », seuls les membres de la région
 *       de plus haute priorité peuvent agir.</li>
 * </ul>
 */
public final class Protection {
    private Protection() {}

    public static boolean isOwner(Region r, @Nullable ServerPlayer p) {
        if (p == null) return false;
        if (r.owners.contains(p.getUUID())) return true;
        if (!r.ownerRoles.isEmpty()) for (String role : Perms.roles(p.getUUID())) if (r.ownerRoles.contains(role.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    public static boolean isMember(Region r, @Nullable ServerPlayer p) {
        if (p == null) return false;
        if (isOwner(r, p) || r.members.contains(p.getUUID())) return true;
        if (!r.memberRoles.isEmpty()) for (String role : Perms.roles(p.getUUID())) if (r.memberRoles.contains(role.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    static boolean applies(String group, Region r, @Nullable ServerPlayer p) {
        return switch (group) {
            case "members" -> isMember(r, p);
            case "owners" -> isOwner(r, p);
            case "nonmembers" -> !isMember(r, p);
            case "nonowners" -> !isOwner(r, p);
            default -> true;
        };
    }

    /** Valeur d'un flag « allow/deny » : TRUE, FALSE ou null (non défini). */
    @Nullable
    public static Boolean test(RegionSet set, String flag, @Nullable ServerPlayer p) {
        Integer tier = null;
        boolean allow = false, deny = false;
        for (Region r : set.regions()) {
            if (tier != null && r.priority < tier) break;
            Region.FlagValue v = r.flags.get(flag);
            if (v == null || !applies(v.group, r, p)) continue;
            tier = r.priority;
            if ("deny".equals(v.value)) deny = true;
            else if ("allow".equals(v.value)) allow = true;
        }
        if (deny) return Boolean.FALSE;
        if (allow) return Boolean.TRUE;
        Region g = set.global();
        if (g != null) {
            Region.FlagValue v = g.flags.get(flag);
            if (v != null && applies(v.group, g, p)) {
                if ("deny".equals(v.value)) return Boolean.FALSE;
                if ("allow".equals(v.value)) return Boolean.TRUE;
            }
        }
        return null;
    }

    @Nullable
    public static Boolean testChain(RegionSet set, @Nullable ServerPlayer p, String... chain) {
        for (String f : chain) {
            Boolean b = test(set, f, p);
            if (b != null) return b;
        }
        return null;
    }

    /** Valeur d'un flag texte / liste (la région de plus haute priorité qui le définit). */
    @Nullable
    public static String string(RegionSet set, String flag, @Nullable ServerPlayer p) {
        for (Region r : set.regions()) {
            Region.FlagValue v = r.flags.get(flag);
            if (v != null && applies(v.group, r, p)) return v.value;
        }
        Region g = set.global();
        if (g != null) {
            Region.FlagValue v = g.flags.get(flag);
            if (v != null && applies(v.group, g, p)) return v.value;
        }
        return null;
    }

    /** Le joueur est-il membre d'au moins une région du niveau de priorité le plus haut ? */
    static boolean memberOfTop(RegionSet set, ServerPlayer p) {
        List<Region> l = set.regions();
        if (l.isEmpty()) return true;
        int top = l.get(0).priority;
        for (Region r : l) {
            if (r.priority < top) break;
            if (isMember(r, p)) return true;
        }
        return false;
    }

    /**
     * Action d'un joueur. buildRelated = sans flag défini, seuls les membres peuvent (comme WorldGuard).
     */
    public static boolean player(ServerPlayer p, Level level, BlockPos pos, boolean buildRelated, String... chain) {
        if (Perms.bypassing(p)) return true;
        RegionSet set = RegionManager.at(level, pos);
        if (set.isEmpty() && set.regions().isEmpty()) return true;
        return player(p, set, buildRelated, chain);
    }

    public static boolean player(ServerPlayer p, RegionSet set, boolean buildRelated, String... chain) {
        if (Perms.bypassing(p)) return true;
        // Un FakePlayer de mod n'est membre de rien : il suit les règles des « non-membres ».
        ServerPlayer subject = Platform.get().isFake(p) ? null : p;
        Boolean b = testChain(set, subject, chain);
        if (b != null) return b;
        if (buildRelated && !set.regions().isEmpty()) return subject != null && memberOfTop(set, subject);
        return true;
    }

    /** Action sans joueur (feu, explosion, mod...). Non défini = autorisé. */
    public static boolean natural(Level level, BlockPos pos, String... chain) {
        RegionSet set = RegionManager.at(level, pos);
        if (set.isEmpty()) return true;
        Boolean b = testChain(set, null, chain);
        return b == null || b;
    }

    public static boolean natural(RegionSet set, String... chain) {
        Boolean b = testChain(set, null, chain);
        return b == null || b;
    }
}
