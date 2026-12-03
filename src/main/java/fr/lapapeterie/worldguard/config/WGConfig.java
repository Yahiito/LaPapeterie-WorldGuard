package fr.lapapeterie.worldguard.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class WGConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> WAND_ITEM;
    public static final ForgeConfigSpec.BooleanValue BYPASS_DEFAULT;
    public static final ForgeConfigSpec.BooleanValue OPS_ALL_PERMISSIONS;
    public static final ForgeConfigSpec.BooleanValue SHOW_SELECTION;
    public static final ForgeConfigSpec.IntValue MOVE_CHECK_TICKS;
    public static final ForgeConfigSpec.BooleanValue MOD_ATTRIBUTION;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("general");
        WAND_ITEM = b.comment("Objet de sélection (clic gauche = point 1, clic droit = point 2).")
                .define("baguette", "minecraft:wooden_axe");
        BYPASS_DEFAULT = b.comment("Les joueurs ayant la permission worldguard.bypass ignorent les protections dès leur connexion.",
                        "false = ils doivent l'activer avec /rg bypass (pratique pour voir les protections en action).")
                .define("bypass_par_defaut", false);
        OPS_ALL_PERMISSIONS = b.comment("Sans La Papeterie - EssentialsX : les opérateurs (niveau 2+) ont toutes les permissions du mod.",
                        "Avec EssentialsX, ce sont ses rôles qui décident (worldguard.*).")
                .define("operateurs_toutes_permissions", true);
        SHOW_SELECTION = b.comment("Affiche le contour de la sélection en particules quand le joueur tient la baguette.")
                .define("afficher_selection", true);
        MOVE_CHECK_TICKS = b.comment("Toutes les combien de ticks on vérifie l'entrée / la sortie des régions (entry, exit, greeting, farewell).")
                .defineInRange("intervalle_deplacement", 4, 1, 40);
        MOD_ATTRIBUTION = b.comment("Attribue les modifications de blocs faites sans joueur au mod qui les fait (règles <mod>:grief).",
                        "À désactiver seulement en cas de problème de performances.")
                .define("attribution_mods", true);
        b.pop();
        SPEC = b.build();
    }

    private WGConfig() {}

    public static <T> T get(ForgeConfigSpec.ConfigValue<T> v, T def) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return def;
        }
    }
}
