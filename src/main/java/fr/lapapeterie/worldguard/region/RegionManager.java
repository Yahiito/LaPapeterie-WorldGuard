package fr.lapapeterie.worldguard.region;

import com.google.gson.reflect.TypeToken;
import fr.lapapeterie.worldguard.LaPapeterieWorldGuard;
import fr.lapapeterie.worldguard.util.Json;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Toutes les régions, par dimension. Stockage : &lt;monde&gt;/lapapeterie_worldguard/regions.json.
 * Les lectures (appelées à chaque modification de bloc) passent par un index immuable par tronçon (chunk),
 * remplacé en bloc à chaque changement : pas de verrou côté lecture.
 */
public final class RegionManager {
    private static final Map<String, Dim> DIMS = new LinkedHashMap<>();
    private static volatile Map<String, Index> INDEX = Map.of();
    private static Path file;

    private RegionManager() {}

    /** Les régions d'une dimension. */
    public static final class Dim {
        public final Map<String, Region> regions = new TreeMap<>();
        public Region global = Region.global();
    }

    /** Index en lecture seule : tronçon (chunk) → régions qui le touchent. */
    private record Index(Map<Long, Region[]> byChunk, Region global, boolean globalHasFlags) {}

    private static final class SaveFile {
        List<String> _aide = List.of(
                "Régions de La Papeterie - WorldGuard. Préférer les commandes /rg ; si ce fichier est modifié à la main, faire /rg reload.");
        Map<String, List<Region>> dimensions = new LinkedHashMap<>();
    }

    // ------------------------------------------------------------------ chargement

    public static synchronized void load(MinecraftServer server) {
        file = server.getWorldPath(LevelResource.ROOT).resolve(LaPapeterieWorldGuard.MODID).resolve("regions.json");
        reload();
    }

    public static synchronized boolean reload() {
        DIMS.clear();
        boolean ok = true;
        if (file != null && Files.exists(file)) {
            SaveFile sf = Json.read(file, new TypeToken<SaveFile>() {}.getType());
            if (sf == null || sf.dimensions == null) {
                LaPapeterieWorldGuard.LOGGER.error("regions.json illisible : aucune région chargée (le fichier n'est pas écrasé tant qu'aucune région n'est modifiée).");
                ok = false;
            } else {
                sf.dimensions.forEach((dim, list) -> {
                    if (list == null) return;
                    Dim d = dim(dim);
                    for (Region r : list) {
                        if (r == null || r.id == null) continue;
                        r.id = r.id.toLowerCase(Locale.ROOT);
                        r.sanitize();
                        if (r.global || Region.GLOBAL.equals(r.id)) {
                            r.global = true;
                            r.sanitize();
                            d.global = r;
                        } else {
                            d.regions.put(r.id, r);
                        }
                    }
                });
            }
        }
        rebuild();
        int n = DIMS.values().stream().mapToInt(d -> d.regions.size()).sum();
        LaPapeterieWorldGuard.LOGGER.info("{} région(s) chargée(s).", n);
        return ok;
    }

    public static synchronized void unload() {
        DIMS.clear();
        INDEX = Map.of();
        file = null;
    }

    public static synchronized void save() {
        rebuild();
        if (file == null) return;
        SaveFile sf = new SaveFile();
        DIMS.forEach((dim, d) -> {
            List<Region> list = new ArrayList<>();
            if (!d.global.flags.isEmpty() || !d.global.members.isEmpty() || !d.global.owners.isEmpty()
                    || !d.global.memberRoles.isEmpty() || !d.global.ownerRoles.isEmpty()) list.add(d.global);
            list.addAll(d.regions.values());
            if (!list.isEmpty()) sf.dimensions.put(dim, list);
        });
        Json.write(file, sf);
    }

    // ------------------------------------------------------------------ accès (thread serveur)

    public static String key(Level level) {
        return level.dimension().location().toString();
    }

    public static synchronized Dim dim(String key) {
        return DIMS.computeIfAbsent(key, k -> new Dim());
    }

    public static Dim dim(Level level) {
        return dim(key(level));
    }

    public static synchronized Region get(Level level, String id) {
        id = id.toLowerCase(Locale.ROOT);
        Dim d = dim(level);
        return Region.GLOBAL.equals(id) ? d.global : d.regions.get(id);
    }

    public static synchronized List<String> dimensions() {
        return new ArrayList<>(DIMS.keySet());
    }

    public static ResourceKey<Level> levelKey(String dim) {
        return ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new ResourceLocation(dim));
    }

    // ------------------------------------------------------------------ index

    private static void rebuild() {
        Map<String, Index> out = new HashMap<>();
        DIMS.forEach((dimKey, d) -> {
            Map<Long, List<Region>> tmp = new HashMap<>();
            for (Region r : d.regions.values()) {
                for (int cx = r.minX >> 4; cx <= r.maxX >> 4; cx++)
                    for (int cz = r.minZ >> 4; cz <= r.maxZ >> 4; cz++)
                        tmp.computeIfAbsent(chunkKey(cx, cz), k -> new ArrayList<>()).add(r);
            }
            Map<Long, Region[]> byChunk = new HashMap<>();
            Comparator<Region> cmp = Comparator.comparingInt((Region r) -> r.priority).reversed().thenComparing(r -> r.id);
            tmp.forEach((k, l) -> {
                l.sort(cmp);
                byChunk.put(k, l.toArray(new Region[0]));
            });
            out.put(dimKey, new Index(byChunk, d.global, !d.global.flags.isEmpty()));
        });
        INDEX = out;
    }

    private static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xffffffffL);
    }

    /** Vrai si la dimension contient au moins une région ou des flags globaux (chemin rapide). */
    public static boolean protects(Level level) {
        Index i = INDEX.get(key(level));
        return i != null && (!i.byChunk.isEmpty() || i.globalHasFlags);
    }

    /** Les régions qui contiennent cette position. */
    public static RegionSet at(Level level, BlockPos pos) {
        return at(level, pos.getX(), pos.getY(), pos.getZ());
    }

    public static RegionSet at(Level level, int x, int y, int z) {
        Index i = INDEX.get(key(level));
        if (i == null) return RegionSet.EMPTY;
        Region[] cands = i.byChunk.get(chunkKey(x >> 4, z >> 4));
        if (cands == null) return i.globalHasFlags || !i.global.members.isEmpty() ? new RegionSet(List.of(), i.global) : RegionSet.EMPTY;
        List<Region> l = new ArrayList<>(2);
        for (Region r : cands) if (r.contains(x, y, z)) l.add(r);
        return new RegionSet(l, i.global);
    }
}
