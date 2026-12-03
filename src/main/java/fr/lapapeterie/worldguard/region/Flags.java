package fr.lapapeterie.worldguard.region;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.util.*;

/**
 * Les flags disponibles : ceux de WorldGuard, plus des règles par mod « &lt;modid&gt;:&lt;action&gt; »
 * (« * » à la place du modid = tous les mods sauf Minecraft).
 */
public final class Flags {
    public enum Type { STATE, STRING, LIST }

    public record Def(String name, Type type, boolean buildRelated, String description) {}

    private static final Map<String, Def> DEFS = new LinkedHashMap<>();

    /** Actions des règles par mod. */
    public static final Map<String, Def> MOD_ACTIONS = new LinkedHashMap<>();

    public static final List<String> GROUPS = List.of("all", "members", "owners", "nonmembers", "nonowners");

    static {
        state("build", true, "Construire en général (casser, poser, utiliser). Sans valeur : réservé aux membres.");
        state("block-break", true, "Casser des blocs.");
        state("block-place", true, "Poser des blocs.");
        state("interact", true, "Clic droit sur les blocs (portes, boutons, machines...).");
        state("use", true, "Portes, boutons, leviers, plaques et blocs sans inventaire.");
        state("chest-access", true, "Ouvrir les coffres et tous les blocs avec inventaire.");
        state("lighter", true, "Allumer du feu (briquet, boule de feu).");
        state("damage-animals", true, "Frapper les animaux.");
        state("vehicle-destroy", true, "Casser bateaux et wagonnets.");
        state("ride", false, "Monter sur une monture ou un véhicule vanilla.");
        state("pvp", false, "Combat entre joueurs.");
        state("mob-damage", false, "Les monstres blessent les joueurs.");
        state("fall-damage", false, "Dégâts de chute.");
        state("invincible", false, "allow = les joueurs ne prennent aucun dégât.");
        state("mob-spawning", false, "Apparition naturelle des créatures (et des cages).");
        state("tnt", false, "La TNT casse les blocs.");
        state("creeper-explosion", false, "Les creepers cassent les blocs.");
        state("other-explosion", false, "Les autres explosions (wither, ghast, lit...) cassent les blocs.");
        state("mob-grief", false, "Les créatures modifient les blocs (wither, ravageur, piétinement...).");
        state("enderman-grief", false, "Les endermen prennent / posent des blocs.");
        state("fire-spread", false, "Le feu se propage et brûle les blocs.");
        state("lava-fire", false, "La lave met le feu.");
        state("lava-flow", false, "La lave coule.");
        state("water-flow", false, "L'eau coule.");
        state("leaf-decay", false, "Les feuilles disparaissent.");
        state("item-drop", false, "Jeter des objets.");
        state("item-pickup", false, "Ramasser des objets.");
        state("exp-drops", false, "Les créatures et blocs lâchent de l'expérience.");
        state("sleep", false, "Dormir dans un lit.");
        state("enderpearl", false, "Se téléporter avec une perle de l'Ender.");
        state("chorus-fruit-teleport", false, "Se téléporter avec un fruit de chorus.");
        state("potion-splash", false, "Lancer des potions jetables.");
        state("send-chat", false, "Parler dans le chat.");
        state("entry", false, "Entrer dans la région.");
        state("exit", false, "Sortir de la région.");
        def("greeting", Type.STRING, false, "Message à l'entrée (codes couleur &).");
        def("farewell", Type.STRING, false, "Message à la sortie (codes couleur &).");
        def("blocked-cmds", Type.LIST, false, "Commandes interdites, séparées par des virgules (ex. : /home,/tpa).");
        def("allowed-cmds", Type.LIST, false, "Seules commandes autorisées, séparées par des virgules.");
        def("deny-spawn", Type.LIST, false, "Entités qui ne peuvent pas apparaître (ex. : minecraft:zombie,mts:*).");

        modAction("break", true, "Casser les blocs de ce mod.");
        modAction("place", true, "Poser les blocs de ce mod.");
        modAction("interact", true, "Clic droit sur les blocs de ce mod.");
        modAction("use", false, "Utiliser les objets de ce mod (clic droit).");
        modAction("attack", false, "Frapper / casser les entités de ce mod (véhicules...).");
        modAction("entity-interact", false, "Clic droit / monter sur les entités de ce mod.");
        modAction("spawn", false, "Apparition des entités de ce mod (y compris posées par un joueur).");
        modAction("grief", false, "Blocs modifiés par le mod lui-même : ses entités, machines, véhicules, explosions...");
        modAction("damage", false, "Les entités de ce mod prennent des dégâts d'explosion.");
    }

    private Flags() {}

    private static void state(String name, boolean build, String desc) {
        def(name, Type.STATE, build, desc);
    }

    private static void def(String name, Type type, boolean build, String desc) {
        DEFS.put(name, new Def(name, type, build, desc));
    }

    private static void modAction(String name, boolean build, String desc) {
        MOD_ACTIONS.put(name, new Def(name, Type.STATE, build, desc));
    }

    public static Collection<Def> vanilla() {
        return DEFS.values();
    }

    /** Définition d'un flag (« pvp », « mts:grief », « *:spawn »...), ou null s'il n'existe pas. */
    public static Def get(String name) {
        Def d = DEFS.get(name);
        if (d != null) return d;
        int i = name.indexOf(':');
        if (i <= 0) return null;
        String mod = name.substring(0, i);
        Def a = MOD_ACTIONS.get(name.substring(i + 1));
        if (a == null) return null;
        if (!mod.equals("*") && !ModList.get().isLoaded(mod) && !mod.matches("[a-z0-9_.-]+")) return null;
        return new Def(name, Type.STATE, a.buildRelated(), a.description());
    }

    public static List<String> modIds() {
        List<String> ids = new ArrayList<>();
        for (IModInfo m : ModList.get().getMods()) {
            String id = m.getModId();
            if (!id.equals("minecraft") && !id.equals("forge")) ids.add(id);
        }
        Collections.sort(ids);
        return ids;
    }

    /** Toutes les suggestions de noms de flags. */
    public static List<String> suggestions() {
        List<String> out = new ArrayList<>(DEFS.keySet());
        for (String a : MOD_ACTIONS.keySet()) out.add("*:" + a);
        for (String id : modIds()) for (String a : MOD_ACTIONS.keySet()) out.add(id + ":" + a);
        return out;
    }

    /** Chaîne « mod d'abord, puis joker » pour une action de mod. */
    public static String[] modChain(String mod, String action, String... then) {
        List<String> l = new ArrayList<>();
        if (mod != null && !mod.equals("minecraft")) {
            l.add(mod + ":" + action);
            l.add("*:" + action);
        }
        l.addAll(Arrays.asList(then));
        return l.toArray(new String[0]);
    }
}
