package fr.lapapeterie.worldguard;

import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.forge.ForgeAdapter;
import com.sk89q.worldedit.world.World;
import fr.lapapeterie.worldguard.config.WGConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Implémentation Forge de {@link Platform}. */
final class ForgePlatform implements Platform {
    private volatile Map<String, String> moduleToMod;

    @Override
    public boolean isModLoaded(String modid) {
        return ModList.get().isLoaded(modid);
    }

    @Override
    public List<String> modIds() {
        List<String> ids = new ArrayList<>();
        for (IModInfo m : ModList.get().getMods()) {
            String id = m.getModId();
            if (!id.equals("minecraft") && !id.equals("forge")) ids.add(id);
        }
        return ids;
    }

    /** Chaque mod Forge est un module Java à part : module → fichier du mod → modid. */
    @Override
    public String modOfClass(Class<?> c) {
        Module m = c.getModule();
        return m == null || !m.isNamed() ? null : modules().get(m.getName());
    }

    private Map<String, String> modules() {
        Map<String, String> m = moduleToMod;
        if (m != null) return m;
        Map<String, String> out = new HashMap<>();
        try {
            for (IModFileInfo f : ModList.get().getModFiles()) {
                if (f.getMods().isEmpty()) continue;
                try {
                    out.put(f.getFile().getSecureJar().name(), f.getMods().get(0).getModId());
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            WG.LOGGER.error("Liste des mods indisponible", e);
        }
        moduleToMod = out;
        return out;
    }

    @Override
    public boolean isFake(Entity e) {
        return e instanceof FakePlayer;
    }

    @Override
    public Player wePlayer(ServerPlayer p) {
        return ForgeAdapter.adaptPlayer(p);
    }

    @Override
    public World weWorld(ServerLevel l) {
        return ForgeAdapter.adapt(l);
    }

    @Override
    public boolean bypassDefault() {
        return WGConfig.get(WGConfig.BYPASS_DEFAULT, false);
    }

    @Override
    public boolean opsAllPermissions() {
        return WGConfig.get(WGConfig.OPS_ALL_PERMISSIONS, true);
    }

    @Override
    public int moveCheckTicks() {
        return WGConfig.get(WGConfig.MOVE_CHECK_TICKS, 4);
    }

    @Override
    public boolean modAttribution() {
        return WGConfig.get(WGConfig.MOD_ATTRIBUTION, true);
    }
}
