package fr.lapapeterie.worldguard.compat;

import fr.lapapeterie.worldguard.LaPapeterieWorldGuard;
import fr.lapapeterie.worldguard.config.WGConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * (WorldEdit est ignoré : c'est l'outil des administrateurs, pas un mod qui modifie le monde tout seul.)
 * Retrouve quel mod est à l'origine d'une action, pour TOUS les mods sans code spécifique :
 * <ol>
 *   <li>on remonte la pile d'appels jusqu'à la première classe qui appartient à un mod (chaque mod Forge est
 *       un module Java à part : module → fichier du mod → modid). Ex. : un véhicule d'Immersive Vehicles qui casse
 *       un bloc en roulant appelle Level.destroyBlock depuis ses propres classes → « mts » ;</li>
 *   <li>sinon, l'entité qui est en train de tiquer (créature d'un mod qui utilise du code vanilla) ;</li>
 *   <li>sinon null : c'est Minecraft lui-même (feu, eau, croissance...).</li>
 * </ol>
 */
public final class Attribution {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final Set<String> IGNORED = Set.of("minecraft", "forge", "worldedit", LaPapeterieWorldGuard.MODID);
    private static volatile Map<String, String> moduleToMod;

    private static final ClassValue<String> MOD_OF_CLASS = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            Module m = type.getModule();
            if (m == null || !m.isNamed()) return "";
            String mod = modules().get(m.getName());
            return mod == null || IGNORED.contains(mod) ? "" : mod;
        }
    };

    private Attribution() {}

    private static Map<String, String> modules() {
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
            LaPapeterieWorldGuard.LOGGER.error("Liste des mods indisponible", e);
        }
        moduleToMod = out;
        return out;
    }

    /** Le mod d'une classe, ou null si c'est Minecraft / Forge / Java. */
    @Nullable
    public static String modOf(Class<?> c) {
        String s = MOD_OF_CLASS.get(c);
        return s.isEmpty() ? null : s;
    }

    /** Premier mod trouvé dans la pile d'appels. */
    @Nullable
    public static String fromStack() {
        return WALKER.walk(frames -> frames.limit(160)
                .map(f -> MOD_OF_CLASS.get(f.getDeclaringClass()))
                .filter(s -> !s.isEmpty())
                .findFirst().orElse(null));
    }

    /**
     * Le mod responsable de l'action en cours : pile d'appels, puis entité donnée, puis entité qui tique.
     * Null = Minecraft.
     */
    @Nullable
    public static String current(@Nullable Entity cause) {
        if (!WGConfig.get(WGConfig.MOD_ATTRIBUTION, true)) return null;
        String m = fromStack();
        if (m != null) return m;
        m = ns(cause);
        if (m != null) return m;
        return ns(Context.actor());
    }

    /** Espace de noms (modid) d'une entité, ou null pour Minecraft. */
    @Nullable
    public static String ns(@Nullable Entity e) {
        if (e == null) return null;
        ResourceLocation k = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return k == null || k.getNamespace().equals("minecraft") ? null : k.getNamespace();
    }

    @Nullable
    public static String ns(Block b) {
        ResourceLocation k = ForgeRegistries.BLOCKS.getKey(b);
        return k == null || k.getNamespace().equals("minecraft") ? null : k.getNamespace();
    }

    @Nullable
    public static String ns(Item i) {
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(i);
        return k == null || k.getNamespace().equals("minecraft") ? null : k.getNamespace();
    }
}
