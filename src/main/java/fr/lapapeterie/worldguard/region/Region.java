package fr.lapapeterie.worldguard.region;

import net.minecraft.core.BlockPos;

import java.util.*;

/** Une région cuboïde (ou la région globale « __global__ » d'une dimension). */
public class Region {
    public static final String GLOBAL = "__global__";

    public String id = "";
    public boolean global = false;
    public int minX, minY, minZ, maxX, maxY, maxZ;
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
        minX = Math.min(a.getX(), b.getX());
        minY = Math.min(a.getY(), b.getY());
        minZ = Math.min(a.getZ(), b.getZ());
        maxX = Math.max(a.getX(), b.getX());
        maxY = Math.max(a.getY(), b.getY());
        maxZ = Math.max(a.getZ(), b.getZ());
    }

    public boolean contains(int x, int y, int z) {
        return global || (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ);
    }

    public boolean contains(BlockPos p) {
        return contains(p.getX(), p.getY(), p.getZ());
    }

    public long volume() {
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
