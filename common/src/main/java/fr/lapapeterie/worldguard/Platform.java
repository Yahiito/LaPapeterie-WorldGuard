package fr.lapapeterie.worldguard;

import net.minecraft.world.entity.Entity;

import org.jetbrains.annotations.Nullable;
import java.util.List;

/** Ce qui dépend du loader (Forge ou Fabric). Chaque loader en installe une implémentation au démarrage. */
public interface Platform {
    /** Implémentation du loader courant. */
    final class Holder {
        public static Platform INSTANCE;

        private Holder() {}
    }

    static Platform get() {
        return Holder.INSTANCE;
    }

    boolean isModLoaded(String modid);

    /** Mods installés, sans Minecraft ni le loader. */
    List<String> modIds();

    /** Le mod qui contient cette classe, ou null (Minecraft, loader, Java...). */
    @Nullable
    String modOfClass(Class<?> c);

    /** Faux joueur d'une machine de mod. */
    boolean isFake(@Nullable Entity e);

    // ------------------------------------------------------------------ configuration

    boolean bypassDefault();

    boolean opsAllPermissions();

    int moveCheckTicks();

    boolean modAttribution();
}
