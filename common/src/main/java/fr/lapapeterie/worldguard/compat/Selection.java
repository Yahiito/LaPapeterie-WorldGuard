package fr.lapapeterie.worldguard.compat;

import fr.lapapeterie.worldguard.region.Region;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sélection d'une zone pour /rg define : celle de WorldEdit s'il est installé (//wand, //pos1, //sel poly...),
 * sinon deux coins posés avec /rg pos1 et /rg pos2. Aucune classe WorldEdit n'est chargée sans WorldEdit.
 */
public final class Selection {
    public static final class NoSelection extends Exception {
        public NoSelection(String msg) {
            super(msg);
        }
    }

    private record Corners(String dim, BlockPos a, BlockPos b) {}

    private static final Map<UUID, Corners> CORNERS = new ConcurrentHashMap<>();

    /** Installé par le loader seulement si WorldEdit est présent (sinon aucune classe WorldEdit n'est chargée). */
    public static volatile WorldEditSelection.Adapter adapter;

    private Selection() {}

    public static boolean worldEdit() {
        return adapter != null;
    }

    /** Coin 1 ou 2 de la sélection intégrée. Renvoie la position posée. */
    public static BlockPos setCorner(ServerPlayer p, int n) {
        BlockPos pos = p.blockPosition();
        String dim = RegionManager.key(p.level());
        CORNERS.compute(p.getUUID(), (k, c) -> {
            if (c == null || !c.dim().equals(dim)) c = new Corners(dim, null, null);
            return n == 1 ? new Corners(dim, pos, c.b()) : new Corners(dim, c.a(), pos);
        });
        return pos;
    }

    /** Applique la sélection du joueur à la région. Renvoie une remarque ou null. */
    public static String apply(ServerPlayer p, Region r) throws NoSelection {
        if (worldEdit()) return WorldEditSelection.apply(p, r);
        Corners c = CORNERS.get(p.getUUID());
        if (c == null || c.a() == null || c.b() == null || !c.dim().equals(RegionManager.key(p.level()))) {
            throw new NoSelection("Placez-vous sur un coin et tapez /rg pos1, puis sur le coin opposé et tapez /rg pos2.");
        }
        r.setBounds(c.a(), c.b());
        return null;
    }

    /** Charge la région dans la sélection du joueur (WorldEdit, ou coins intégrés). */
    public static void select(ServerPlayer p, Region r) {
        if (worldEdit()) {
            WorldEditSelection.select(p, r);
            return;
        }
        CORNERS.put(p.getUUID(), new Corners(RegionManager.key(p.level()),
                new BlockPos(r.minX, r.minY, r.minZ), new BlockPos(r.maxX, r.maxY, r.maxZ)));
    }

    public static void logout(UUID id) {
        CORNERS.remove(id);
    }
}
