package fr.lapapeterie.worldguard;

import com.mojang.logging.LogUtils;
import fr.lapapeterie.worldguard.command.RegionCommands;
import fr.lapapeterie.worldguard.config.WGConfig;
import fr.lapapeterie.worldguard.event.PlayerTracker;
import fr.lapapeterie.worldguard.event.ProtectionEvents;
import fr.lapapeterie.worldguard.perm.Perms;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * La Papeterie - WorldGuard : les régions protégées du plugin WorldGuard pour Forge 1.20.1.
 * Mod 100 % serveur. En plus des flags classiques, chaque mod installé reçoit ses propres règles
 * (« mts:grief », « create:break »...) grâce à l'attribution des modifications de blocs (voir compat/Attribution).
 */
@Mod(LaPapeterieWorldGuard.MODID)
public class LaPapeterieWorldGuard {
    public static final String MODID = "lapapeterie_worldguard";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LaPapeterieWorldGuard() {
        try {
            Files.createDirectories(configDir());
        } catch (IOException e) {
            LOGGER.error("Impossible de créer le dossier de configuration", e);
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, WGConfig.SPEC, MODID + "/config.toml");
        MinecraftForge.EVENT_BUS.register(new ProtectionEvents());
        MinecraftForge.EVENT_BUS.register(new PlayerTracker());
        MinecraftForge.EVENT_BUS.register(new RegionCommands());
        MinecraftForge.EVENT_BUS.addListener((ServerStartingEvent e) -> {
            Perms.init();
            RegionManager.load(e.getServer());
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> RegionManager.unload());
    }

    /** config/lapapeterie_worldguard/ */
    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve(MODID);
    }
}
