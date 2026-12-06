package fr.lapapeterie.worldguard.fabric;

import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.fabric.FabricAdapter;
import com.sk89q.worldedit.world.World;
import fr.lapapeterie.worldguard.Platform;
import fr.lapapeterie.worldguard.WG;
import fr.lapapeterie.worldguard.util.Json;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Implémentation Fabric de {@link Platform}, avec la configuration en JSON. */
final class FabricPlatform implements Platform {
    /** config/lapapeterie_worldguard/config.json (mêmes options que le config.toml de Forge). */
    static final class Config {
        boolean bypass_par_defaut = false;
        boolean operateurs_toutes_permissions = true;
        int intervalle_deplacement = 4;
        boolean attribution_mods = true;
    }

    private final Config cfg;
    private volatile Map<Path, String> pathToMod;

    FabricPlatform() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(WG.MODID).resolve("config.json");
        Config c = Files.exists(file) ? Json.read(file, Config.class) : null;
        if (c == null) c = new Config();
        c.intervalle_deplacement = Math.max(1, Math.min(40, c.intervalle_deplacement));
        Json.write(file, c);
        cfg = c;
    }

    @Override
    public boolean isModLoaded(String modid) {
        return FabricLoader.getInstance().isModLoaded(modid);
    }

    @Override
    public List<String> modIds() {
        List<String> ids = new ArrayList<>();
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
            String id = m.getMetadata().getId();
            if (!ignored(id) && m.getContainingMod().isEmpty()) ids.add(id);
        }
        return ids;
    }

    private static boolean ignored(String id) {
        return id.equals("minecraft") || id.equals("java") || id.startsWith("fabric");
    }

    /** Fichier (jar ou dossier) d'où vient la classe → mod qui le déclare. */
    @Override
    public String modOfClass(Class<?> c) {
        try {
            var src = c.getProtectionDomain().getCodeSource();
            if (src == null) return null;
            URL url = src.getLocation();
            if (url == null || !"file".equals(url.getProtocol())) return null;
            String id = paths().get(Paths.get(url.toURI()).toAbsolutePath().normalize());
            return id == null || ignored(id) ? null : id;
        } catch (Exception e) {
            return null;
        }
    }

    private Map<Path, String> paths() {
        Map<Path, String> m = pathToMod;
        if (m != null) return m;
        Map<Path, String> out = new HashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            try {
                if (mod.getOrigin().getKind() != ModOrigin.Kind.PATH) continue;
                String id = mod.getContainingMod().map(p -> p.getMetadata().getId()).orElse(mod.getMetadata().getId());
                for (Path p : mod.getOrigin().getPaths()) out.putIfAbsent(p.toAbsolutePath().normalize(), id);
            } catch (Exception ignored) {
            }
        }
        pathToMod = out;
        return out;
    }

    @Override
    public boolean isFake(Entity e) {
        return e instanceof FakePlayer;
    }

    @Override
    public Player wePlayer(ServerPlayer p) {
        return FabricAdapter.adaptPlayer(p);
    }

    @Override
    public World weWorld(ServerLevel l) {
        return FabricAdapter.adapt(l);
    }

    @Override
    public boolean bypassDefault() {
        return cfg.bypass_par_defaut;
    }

    @Override
    public boolean opsAllPermissions() {
        return cfg.operateurs_toutes_permissions;
    }

    @Override
    public int moveCheckTicks() {
        return cfg.intervalle_deplacement;
    }

    @Override
    public boolean modAttribution() {
        return cfg.attribution_mods;
    }
}
