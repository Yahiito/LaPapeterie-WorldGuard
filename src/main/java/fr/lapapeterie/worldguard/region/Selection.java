package fr.lapapeterie.worldguard.region;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sélection cuboïde d'un joueur (comme WorldEdit). */
public final class Selection {
    public ResourceKey<Level> dim;
    public BlockPos pos1;
    public BlockPos pos2;

    private static final Map<UUID, Selection> ALL = new ConcurrentHashMap<>();

    public static Selection of(UUID id) {
        return ALL.computeIfAbsent(id, k -> new Selection());
    }

    public static void clear(UUID id) {
        ALL.remove(id);
    }

    public boolean complete() {
        return pos1 != null && pos2 != null;
    }

    public void set(ResourceKey<Level> d, boolean first, BlockPos p) {
        if (dim != null && !dim.equals(d)) {
            pos1 = null;
            pos2 = null;
        }
        dim = d;
        if (first) pos1 = p.immutable();
        else pos2 = p.immutable();
    }

    public long volume() {
        if (!complete()) return 0;
        return (long) (Math.abs(pos1.getX() - pos2.getX()) + 1) * (Math.abs(pos1.getY() - pos2.getY()) + 1)
                * (Math.abs(pos1.getZ() - pos2.getZ()) + 1);
    }
}
