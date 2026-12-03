package fr.lapapeterie.worldguard.region;

import net.minecraft.core.BlockPos;

import java.util.*;

/** Une région cuboïde (ou la région globale « __global__ » d'une dimension). */
public class Region {
    public static final String GLOBAL = "__global__";

    public String id = "";
    public boolean global = false;
    public int minX, minY, minZ, maxX, maxY, maxZ;
    /** Polygone (comme //sel poly de WorldEdit) : sommets [x, z] ; null = cuboïde. */
    public List<int[]> points = null;
    public int priority = 0;
    public Set<UUID> owners = new LinkedHashSet<>();
    public Set<UUID> members = new LinkedHashSet<>();
    public Set<String> ownerRoles = new LinkedHashSet<>();
    public Set<String> memberRoles = new LinkedHashSet<>();
    /** Noms connus des joueurs (affichage seulement). */
    public Map<String, String> names = new LinkedHashMap<>();
    public Map<String, FlagValue> flags = new TreeMap<>();

    public static class FlagValue {
        public String value = "";
        /** all, members, owners, nonmembers, nonowners */
        public String group = "all";

        public FlagValue() {}

        public FlagValue(String value, String group) {
            this.value = value;
            this.group = group;
        }
    }

    public Region() {}

    public Region(String id, BlockPos a, BlockPos b) {
        this.id = id;
        setBounds(a, b);
    }

    public static Region global() {
        Region r = new Region();
        r.id = GLOBAL;
        r.global = true;
        r.priority = Integer.MIN_VALUE;
        return r;
    }

    public void setBounds(BlockPos a, BlockPos b) {
        points = null;
        minX = Math.min(a.getX(), b.getX());
        minY = Math.min(a.getY(), b.getY());
        minZ = Math.min(a.getZ(), b.getZ());
        maxX = Math.max(a.getX(), b.getX());
        maxY = Math.max(a.getY(), b.getY());
        maxZ = Math.max(a.getZ(), b.getZ());
    }

    public boolean contains(int x, int y, int z) {
        if (global) return true;
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) return false;
        return points == null || points.size() < 3 || inPolygon(x, z);
    }

    public boolean isPolygon() {
        return points != null && points.size() >= 3;
    }

    /** Point dans le polygone, bords compris (même algorithme que WorldGuard). */
    private boolean inPolygon(int tx, int tz) {
        boolean inside = false;
        int n = points.size();
        int xOld = points.get(n - 1)[0], zOld = points.get(n - 1)[1];
        for (int[] pt : points) {
            int xNew = pt[0], zNew = pt[1];
            if (xNew == tx && zNew == tz) return true;
            int x1, z1, x2, z2;
            if (xNew > xOld) {
                x1 = xOld; x2 = xNew; z1 = zOld; z2 = zNew;
            } else {
                x1 = xNew; x2 = xOld; z1 = zNew; z2 = zOld;
            }
            if (x1 <= tx && tx <= x2) {
                long cross = ((long) tz - z1) * (x2 - x1) - ((long) z2 - z1) * (tx - x1);
                if (cross == 0) {
                    if ((z1 <= tz) == (tz <= z2)) return true;
                } else if (cross < 0 && x1 != tx) {
                    inside = !inside;
                }
            }
            xOld = xNew;
            zOld = zNew;
        }
        return inside;
    }

    /** Polygone : sommets + hauteurs ; les limites deviennent la boîte englobante. */
    public void setPolygon(List<int[]> pts, int y1, int y2) {
        points = new ArrayList<>(pts);
        minX = maxX = pts.get(0)[0];
        minZ = maxZ = pts.get(0)[1];
        for (int[] p : pts) {
            minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[1]); maxZ = Math.max(maxZ, p[1]);
        }
        minY = Math.min(y1, y2);
        maxY = Math.max(y1, y2);
    }

    public boolean contains(BlockPos p) {
        return contains(p.getX(), p.getY(), p.getZ());
    }

    public long volume() {
        if (isPolygon()) {
            long c = 0;
            for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) if (inPolygon(x, z)) c++;
            return c * (maxY - minY + 1);
        }
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public BlockPos min() {
        return new BlockPos(minX, minY, minZ);
    }

    public BlockPos max() {
        return new BlockPos(maxX, maxY, maxZ);
    }

    void sanitize() {
        if (owners == null) owners = new LinkedHashSet<>();
        if (members == null) members = new LinkedHashSet<>();
        if (ownerRoles == null) ownerRoles = new LinkedHashSet<>();
        if (memberRoles == null) memberRoles = new LinkedHashSet<>();
        if (names == null) names = new LinkedHashMap<>();
        if (flags == null) flags = new TreeMap<>();
        else flags = new TreeMap<>(flags);
        flags.values().removeIf(Objects::isNull);
        for (FlagValue v : flags.values()) {
            if (v.value == null) v.value = "";
            if (v.group == null || v.group.isEmpty()) v.group = "all";
        }
        if (global) priority = Integer.MIN_VALUE;
    }
}
