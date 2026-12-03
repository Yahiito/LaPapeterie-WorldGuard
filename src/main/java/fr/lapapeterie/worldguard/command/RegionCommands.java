package fr.lapapeterie.worldguard.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.lapapeterie.worldguard.event.PlayerTracker;
import fr.lapapeterie.worldguard.perm.Perms;
import fr.lapapeterie.worldguard.region.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static fr.lapapeterie.worldguard.util.Msg.*;

/** /rg (alias /region, /regions) */
public class RegionCommands {
    private static final List<String> NODES = List.of("define", "redefine", "remove", "list", "info", "select", "flag",
            "members", "priority", "teleport", "bypass", "reload");

    @SubscribeEvent
    public void onRegister(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        var root = d.register(build("rg"));
        d.register(Commands.literal("region").requires(root.getRequirement()).redirect(root));
        d.register(Commands.literal("regions").requires(root.getRequirement()).redirect(root));
    }

    private static Predicate<CommandSourceStack> perm(String node) {
        return s -> Perms.has(s, node);
    }

    private static Predicate<CommandSourceStack> permOrOwn(String node) {
        return s -> Perms.has(s, node) || Perms.has(s, node + ".own");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        SuggestionProvider<CommandSourceStack> ids = (c, b) -> SharedSuggestionProvider.suggest(regionIds(c.getSource()), b);
        SuggestionProvider<CommandSourceStack> flags = (c, b) -> SharedSuggestionProvider.suggest(Flags.suggestions(), b);

        return Commands.literal(name)
                .requires(s -> Perms.has(s, "worldguard.wand") || NODES.stream().anyMatch(n -> Perms.has(s, "worldguard.region." + n) || Perms.has(s, "worldguard.region." + n + ".own")))
                .executes(c -> help(c.getSource()))
                .then(Commands.literal("aide").executes(c -> help(c.getSource())))
                .then(Commands.literal("help").executes(c -> help(c.getSource())))
                // --- sélection
                .then(Commands.literal("wand").requires(perm("worldguard.wand")).executes(c -> wand(c.getSource())))
                .then(Commands.literal("pos1").requires(perm("worldguard.wand")).executes(c -> pos(c.getSource(), true)))
                .then(Commands.literal("pos2").requires(perm("worldguard.wand")).executes(c -> pos(c.getSource(), false)))
                .then(Commands.literal("sel").requires(perm("worldguard.wand"))
                        .then(Commands.literal("vert").executes(c -> selVert(c.getSource())))
                        .then(Commands.literal("clear").executes(c -> {
                            Selection.clear(c.getSource().getPlayerOrException().getUUID());
                            ok(c.getSource(), "Sélection effacée.");
                            return 1;
                        })))
                // --- régions
                .then(Commands.literal("define").requires(perm("worldguard.region.define"))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .executes(c -> define(c, false))))
                .then(Commands.literal("redefine").requires(permOrOwn("worldguard.region.redefine"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(c -> define(c, true))))
                .then(Commands.literal("remove").requires(perm("worldguard.region.remove"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(RegionCommands::remove)))
                .then(Commands.literal("list").requires(perm("worldguard.region.list"))
                        .executes(c -> list(c.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(c -> list(c.getSource(), IntegerArgumentType.getInteger(c, "page")))))
                .then(Commands.literal("info").requires(permOrOwn("worldguard.region.info"))
                        .executes(c -> infoHere(c.getSource()))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(c -> info(c.getSource(), StringArgumentType.getString(c, "id")))))
                .then(Commands.literal("select").requires(permOrOwn("worldguard.region.select"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(RegionCommands::select)))
                .then(Commands.literal("flag").requires(permOrOwn("worldguard.region.flag"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .then(Commands.argument("flag", StringArgumentType.string()).suggests(flags)
                                        .executes(c -> flag(c, ""))
                                        .then(Commands.argument("valeur", StringArgumentType.greedyString())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("allow", "deny", "-g nonmembers deny", "-g members allow", "-g nonmembers", "-g members", "-g owners"), b))
                                                .executes(c -> flag(c, StringArgumentType.getString(c, "valeur")))))))
                .then(Commands.literal("flags").executes(c -> flagList(c.getSource())))
                .then(Commands.literal("mods").executes(c -> modList(c.getSource())))
                .then(memberCmd("addmember", true, false))
                .then(memberCmd("removemember", false, false))
                .then(memberCmd("addowner", true, true))
                .then(memberCmd("removeowner", false, true))
                .then(Commands.literal("priority").requires(perm("worldguard.region.priority"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .then(Commands.argument("priorite", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(RegionCommands::priority))))
                .then(Commands.literal("tp").requires(permOrOwn("worldguard.region.teleport"))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(RegionCommands::teleport)))
                .then(Commands.literal("bypass").requires(perm("worldguard.bypass"))
                        .executes(c -> {
                            boolean on = Perms.toggleBypass(c.getSource().getPlayerOrException());
                            ok(c.getSource(), on ? "Bypass ACTIVÉ : les protections ne s'appliquent plus à vous."
                                    : "Bypass désactivé : les protections s'appliquent à vous.");
                            return 1;
                        }))
                .then(Commands.literal("reload").requires(perm("worldguard.region.reload"))
                        .executes(c -> {
                            boolean okk = RegionManager.reload();
                            if (okk) ok(c.getSource(), "Régions rechargées depuis regions.json.");
                            else fail(c.getSource(), "regions.json illisible : voir la console.");
                            return 1;
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> memberCmd(String name, boolean add, boolean owner) {
        SuggestionProvider<CommandSourceStack> ids = (c, b) -> SharedSuggestionProvider.suggest(regionIds(c.getSource()), b);
        return Commands.literal(name).requires(permOrOwn("worldguard.region.members"))
                .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                        .then(Commands.argument("cibles", StringArgumentType.greedyString())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                                .executes(c -> members(c, add, owner))));
    }

    // ------------------------------------------------------------------ utilitaires

    private static Collection<String> regionIds(CommandSourceStack s) {
        List<String> l = new ArrayList<>(RegionManager.dim(s.getLevel()).regions.keySet());
        l.add(Region.GLOBAL);
        return l;
    }

    /** Région à modifier : il faut la permission, ou la variante « .own » et être propriétaire. */
    private static Region editable(CommandSourceStack s, String id, String node) {
        Region r = RegionManager.get(s.getLevel(), id);
        if (r == null) {
            s.sendFailure(Component.literal("La région « " + id + " » n'existe pas dans cette dimension."));
            return null;
        }
        if (Perms.has(s, node)) return r;
        if (Perms.has(s, node + ".own") && s.getEntity() instanceof ServerPlayer p && Protection.isOwner(r, p)) return r;
        s.sendFailure(Component.literal("Vous n'êtes pas propriétaire de la région « " + r.id + " »."));
        return null;
    }

    private static boolean validId(String id) {
        return id.matches("[a-z0-9_\\-]{1,48}") && !id.equals(Region.GLOBAL);
    }

    private static int help(CommandSourceStack s) {
        s.sendSuccess(() -> Component.literal("=== La Papeterie - WorldGuard ===").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), false);
        String[] lines = {
                "/rg wand : baguette (clic gauche = point 1, clic droit = point 2)",
                "/rg pos1 | pos2 : point à vos pieds  •  /rg sel vert : toute la hauteur",
                "/rg define <id> : crée la région depuis la sélection",
                "/rg redefine <id>  •  /rg remove <id>  •  /rg select <id>",
                "/rg list  •  /rg info [id]  •  /rg tp <id>",
                "/rg flag <id> <flag> [-g groupe] [valeur] (sans valeur = supprime)",
                "/rg flags : tous les flags  •  /rg mods : mods utilisables en règles",
                "/rg addmember|removemember|addowner|removeowner <id> <joueurs | r:role>",
                "/rg priority <id> <n>  •  /rg bypass  •  /rg reload",
                "Région globale de la dimension : __global__"};
        for (String l : lines) s.sendSuccess(() -> Component.literal(l).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    // ------------------------------------------------------------------ sélection

    private static int wand(CommandSourceStack s) throws CommandSyntaxException {
        ServerPlayer p = s.getPlayerOrException();
        String id = fr.lapapeterie.worldguard.config.WGConfig.get(fr.lapapeterie.worldguard.config.WGConfig.WAND_ITEM, "minecraft:wooden_axe");
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (item == null || item == net.minecraft.world.item.Items.AIR) return fail(s, "Objet de baguette inconnu : " + id);
        if (!p.getInventory().add(new ItemStack(item))) p.drop(new ItemStack(item), false);
        ok(s, "Baguette donnée : clic gauche = point 1, clic droit = point 2.");
        return 1;
    }

    private static int pos(CommandSourceStack s, boolean first) throws CommandSyntaxException {
        ServerPlayer p = s.getPlayerOrException();
        PlayerTracker.select(p, first, p.blockPosition());
        return 1;
    }

    private static int selVert(CommandSourceStack s) throws CommandSyntaxException {
        ServerPlayer p = s.getPlayerOrException();
        Selection sel = Selection.of(p.getUUID());
        if (!sel.complete()) return fail(s, "Faites d'abord une sélection (points 1 et 2).");
        Level l = p.level();
        sel.pos1 = new BlockPos(sel.pos1.getX(), l.getMinBuildHeight(), sel.pos1.getZ());
        sel.pos2 = new BlockPos(sel.pos2.getX(), l.getMaxBuildHeight() - 1, sel.pos2.getZ());
        ok(s, "Sélection étendue de Y=" + l.getMinBuildHeight() + " à Y=" + (l.getMaxBuildHeight() - 1) + " (" + sel.volume() + " blocs).");
        return 1;
    }

    // ------------------------------------------------------------------ define / remove

    private static int define(CommandContext<CommandSourceStack> c, boolean redefine) throws CommandSyntaxException {
        CommandSourceStack s = c.getSource();
        ServerPlayer p = s.getPlayerOrException();
        String id = StringArgumentType.getString(c, "id").toLowerCase(Locale.ROOT);
        Selection sel = Selection.of(p.getUUID());
        if (!sel.complete() || !p.level().dimension().equals(sel.dim))
            return fail(s, "Sélectionnez d'abord une zone dans cette dimension : /rg wand, puis clic gauche et clic droit.");
        Region r;
        if (redefine) {
            r = editable(s, id, "worldguard.region.redefine");
            if (r == null) return 0;
            if (r.global) return fail(s, "La région globale n'a pas de limites.");
            r.setBounds(sel.pos1, sel.pos2);
            RegionManager.save();
            ok(s, "Région « " + id + " » redéfinie (" + r.volume() + " blocs).");
            return 1;
        }
        if (!validId(id)) return fail(s, "Nom invalide : lettres minuscules, chiffres, _ et - (48 max).");
        RegionManager.Dim d = RegionManager.dim(p.level());
        if (d.regions.containsKey(id)) return fail(s, "La région « " + id + " » existe déjà (/rg redefine pour la redimensionner).");
        r = new Region(id, sel.pos1, sel.pos2);
        r.owners.add(p.getUUID());
        r.names.put(p.getUUID().toString(), p.getGameProfile().getName());
        synchronized (RegionManager.class) {
            d.regions.put(id, r);
        }
        RegionManager.save();
        ok(s, "Région « " + id + " » créée (" + r.volume() + " blocs). Vous en êtes propriétaire.");
        info(s, "Sans flag, seuls les membres peuvent y construire. Ex. : /rg flag " + id + " pvp deny");
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        String id = StringArgumentType.getString(c, "id").toLowerCase(Locale.ROOT);
        if (id.equals(Region.GLOBAL)) {
            RegionManager.Dim d = RegionManager.dim(s.getLevel());
            d.global = Region.global();
            RegionManager.save();
            ok(s, "Région globale remise à zéro.");
            return 1;
        }
        RegionManager.Dim d = RegionManager.dim(s.getLevel());
        Region r;
        synchronized (RegionManager.class) {
            r = d.regions.remove(id);
        }
        if (r == null) return fail(s, "La région « " + id + " » n'existe pas dans cette dimension.");
        RegionManager.save();
        ok(s, "Région « " + id + " » supprimée.");
        return 1;
    }

    // ------------------------------------------------------------------ list / info

    private static int list(CommandSourceStack s, int page) {
        List<Region> all = new ArrayList<>(RegionManager.dim(s.getLevel()).regions.values());
        if (all.isEmpty()) {
            info(s, "Aucune région dans cette dimension.");
            return 1;
        }
        int per = 10, pages = (all.size() + per - 1) / per;
        page = Math.min(page, pages);
        int from = (page - 1) * per;
        int pg = page;
        s.sendSuccess(() -> Component.literal("Régions (" + all.size() + ") — page " + pg + "/" + pages).withStyle(ChatFormatting.DARK_GREEN), false);
        for (Region r : all.subList(from, Math.min(all.size(), from + per))) {
            MutableComponent line = Component.literal(" • " + r.id).withStyle(st -> st.withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rg info " + r.id))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Voir les infos"))));
            line.append(Component.literal("  " + r.minX + "," + r.minY + "," + r.minZ + " → " + r.maxX + "," + r.maxY + "," + r.maxZ
                    + "  (priorité " + r.priority + ")").withStyle(ChatFormatting.GRAY));
            s.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int infoHere(CommandSourceStack s) throws CommandSyntaxException {
        ServerPlayer p = s.getPlayerOrException();
        RegionSet set = RegionManager.at(p.level(), p.blockPosition());
        if (set.regions().isEmpty()) {
            info(s, "Aucune région ici. (/rg info " + Region.GLOBAL + " pour la région globale)");
            return 1;
        }
        for (Region r : set.regions()) info(s, r.id);
        return 1;
    }

    private static int info(CommandSourceStack s, String id) {
        Region r = RegionManager.get(s.getLevel(), id);
        if (r == null) return fail(s, "La région « " + id + " » n'existe pas dans cette dimension.");
        boolean can = Perms.has(s, "worldguard.region.info")
                || (Perms.has(s, "worldguard.region.info.own") && s.getEntity() instanceof ServerPlayer p && Protection.isMember(r, p));
        if (!can) return fail(s, "Vous n'êtes pas membre de cette région.");
        MinecraftServer server = s.getServer();
        s.sendSuccess(() -> Component.literal("=== Région " + r.id + " ===").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), false);
        if (!r.global) {
            line(s, "Limites", r.minX + ", " + r.minY + ", " + r.minZ + " → " + r.maxX + ", " + r.maxY + ", " + r.maxZ + " (" + r.volume() + " blocs)");
            line(s, "Priorité", String.valueOf(r.priority));
        }
        line(s, "Propriétaires", people(server, r, r.owners, r.ownerRoles));
        line(s, "Membres", people(server, r, r.members, r.memberRoles));
        if (r.flags.isEmpty()) line(s, "Flags", "aucun");
        else {
            line(s, "Flags", "");
            r.flags.forEach((k, v) -> {
                String g = "all".equals(v.group) ? "" : " [-g " + v.group + "]";
                MutableComponent c = Component.literal("   " + k + g + " : ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(v.value).withStyle("deny".equals(v.value) ? ChatFormatting.RED
                                : "allow".equals(v.value) ? ChatFormatting.GREEN : ChatFormatting.WHITE));
                s.sendSuccess(() -> c, false);
            });
        }
        return 1;
    }

    private static void line(CommandSourceStack s, String k, String v) {
        s.sendSuccess(() -> Component.literal(k + " : ").withStyle(ChatFormatting.GOLD).append(Component.literal(v).withStyle(ChatFormatting.WHITE)), false);
    }

    private static String people(MinecraftServer server, Region r, Set<UUID> ids, Set<String> roles) {
        List<String> out = new ArrayList<>();
        for (UUID id : ids) out.add(name(server, r, id));
        for (String role : roles) out.add("r:" + role);
        return out.isEmpty() ? "aucun" : String.join(", ", out);
    }

    private static String name(MinecraftServer server, Region r, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return p.getGameProfile().getName();
        String n = r.names.get(id.toString());
        if (n != null) return n;
        return server.getProfileCache() == null ? id.toString()
                : server.getProfileCache().get(id).map(GameProfile::getName).orElse(id.toString());
    }

    private static int select(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack s = c.getSource();
        ServerPlayer p = s.getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        Region r = editable(s, id, "worldguard.region.select");
        if (r == null) return 0;
        if (r.global) return fail(s, "La région globale n'a pas de limites.");
        Selection sel = Selection.of(p.getUUID());
        sel.dim = p.level().dimension();
        sel.pos1 = r.min();
        sel.pos2 = r.max();
        ok(s, "Région « " + r.id + " » sélectionnée (tenez la baguette pour voir le contour).");
        return 1;
    }

    // ------------------------------------------------------------------ flags

    private static int flag(CommandContext<CommandSourceStack> c, String rest) {
        CommandSourceStack s = c.getSource();
        Region r = editable(s, StringArgumentType.getString(c, "id"), "worldguard.region.flag");
        if (r == null) return 0;
        String name = StringArgumentType.getString(c, "flag").toLowerCase(Locale.ROOT);
        Flags.Def def = Flags.get(name);
        if (def == null) return fail(s, "Flag inconnu : " + name + " (voir /rg flags).");

        String group = "all";
        String value = rest.trim();
        if (value.startsWith("-g ")) {
            String[] parts = value.split("\\s+", 3);
            if (parts.length < 2) return fail(s, "Utilisation : -g <all|members|owners|nonmembers|nonowners> [valeur]");
            group = parts[1].toLowerCase(Locale.ROOT);
            value = parts.length > 2 ? parts[2].trim() : "";
            if (!Flags.GROUPS.contains(group)) return fail(s, "Groupe inconnu : " + group + " (" + String.join(", ", Flags.GROUPS) + ").");
        }

        if (value.isEmpty()) {
            if (!group.equals("all")) {
                Region.FlagValue v = r.flags.get(name);
                if (v == null) return fail(s, "Le flag " + name + " n'est pas défini sur « " + r.id + " ».");
                v.group = group;
                RegionManager.save();
                ok(s, "Flag " + name + " de « " + r.id + " » : groupe " + group + ".");
                return 1;
            }
            if (r.flags.remove(name) == null) return fail(s, "Le flag " + name + " n'est pas défini sur « " + r.id + " ».");
            RegionManager.save();
            ok(s, "Flag " + name + " retiré de « " + r.id + " ».");
            return 1;
        }
        if (def.type() == Flags.Type.STATE) {
            value = value.toLowerCase(Locale.ROOT);
            if (value.equals("autoriser") || value.equals("oui")) value = "allow";
            if (value.equals("interdire") || value.equals("non")) value = "deny";
            if (!value.equals("allow") && !value.equals("deny")) return fail(s, "Valeur attendue : allow ou deny.");
        }
        r.flags.put(name, new Region.FlagValue(value, group));
        RegionManager.save();
        String g = group.equals("all") ? "" : " (groupe " + group + ")";
        ok(s, "Flag " + name + " = " + value + g + " sur « " + r.id + " ».");
        return 1;
    }

    private static int flagList(CommandSourceStack s) {
        s.sendSuccess(() -> Component.literal("=== Flags ===").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), false);
        for (Flags.Def d : Flags.vanilla()) {
            String t = switch (d.type()) {
                case STATE -> "allow/deny";
                case STRING -> "texte";
                case LIST -> "liste";
            };
            MutableComponent c = Component.literal(d.name()).withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(" (" + t + ") ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(d.description()).withStyle(ChatFormatting.GRAY));
            s.sendSuccess(() -> c, false);
        }
        s.sendSuccess(() -> Component.literal("=== Règles par mod : <modid>:<action> ou *:<action> ===").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), false);
        for (Flags.Def d : Flags.MOD_ACTIONS.values()) {
            MutableComponent c = Component.literal("<mod>:" + d.name()).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" " + d.description()).withStyle(ChatFormatting.GRAY));
            s.sendSuccess(() -> c, false);
        }
        info(s, "Ex. : /rg flag ville mts:grief deny  (les véhicules ne cassent plus de blocs, ils peuvent toujours être détruits)");
        return 1;
    }

    private static int modList(CommandSourceStack s) {
        List<String> ids = Flags.modIds();
        s.sendSuccess(() -> Component.literal("Mods installés (" + ids.size() + ") : ").withStyle(ChatFormatting.DARK_GREEN)
                .append(Component.literal(String.join(", ", ids)).withStyle(ChatFormatting.GRAY)), false);
        return 1;
    }

    // ------------------------------------------------------------------ membres

    private static int members(CommandContext<CommandSourceStack> c, boolean add, boolean owner) {
        CommandSourceStack s = c.getSource();
        Region r = editable(s, StringArgumentType.getString(c, "id"), "worldguard.region.members");
        if (r == null) return 0;
        MinecraftServer server = s.getServer();
        List<String> done = new ArrayList<>();
        for (String t : StringArgumentType.getString(c, "cibles").split("[\\s,]+")) {
            if (t.isBlank()) continue;
            if (t.toLowerCase(Locale.ROOT).startsWith("r:")) {
                String role = t.substring(2).toLowerCase(Locale.ROOT);
                Set<String> set = owner ? r.ownerRoles : r.memberRoles;
                if (add ? set.add(role) : set.remove(role)) done.add("rôle " + role);
                continue;
            }
            Optional<GameProfile> gp = Optional.ofNullable(server.getPlayerList().getPlayerByName(t)).map(ServerPlayer::getGameProfile);
            if (gp.isEmpty() && server.getProfileCache() != null) gp = server.getProfileCache().get(t);
            if (gp.isEmpty()) {
                fail(s, "Joueur inconnu : " + t + " (il doit s'être déjà connecté).");
                continue;
            }
            UUID id = gp.get().getId();
            Set<UUID> set = owner ? r.owners : r.members;
            if (add) {
                r.names.put(id.toString(), gp.get().getName());
                if (set.add(id)) done.add(gp.get().getName());
            } else if (set.remove(id)) done.add(gp.get().getName());
        }
        if (done.isEmpty()) return fail(s, "Aucun changement.");
        RegionManager.save();
        String what = owner ? "propriétaire(s)" : "membre(s)";
        ok(s, (add ? "Ajouté comme " : "Retiré des ") + what + " de « " + r.id + " » : " + String.join(", ", done));
        return done.size();
    }

    private static int priority(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        Region r = editable(s, StringArgumentType.getString(c, "id"), "worldguard.region.priority");
        if (r == null) return 0;
        if (r.global) return fail(s, "La région globale a toujours la priorité la plus basse.");
        r.priority = IntegerArgumentType.getInteger(c, "priorite");
        RegionManager.save();
        ok(s, "Priorité de « " + r.id + " » : " + r.priority + ".");
        return 1;
    }

    private static int teleport(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack s = c.getSource();
        ServerPlayer p = s.getPlayerOrException();
        Region r = RegionManager.get(s.getLevel(), StringArgumentType.getString(c, "id"));
        if (r == null || r.global) return fail(s, "Région introuvable dans cette dimension.");
        if (!Perms.has(s, "worldguard.region.teleport") && !Protection.isMember(r, p)) return fail(s, "Vous n'êtes pas membre de cette région.");
        ServerLevel l = (ServerLevel) p.level();
        int x = (r.minX + r.maxX) / 2, z = (r.minZ + r.maxZ) / 2;
        int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y > r.maxY + 1 || y < r.minY) y = r.minY;
        p.teleportTo(l, x + 0.5, y, z + 0.5, p.getYRot(), p.getXRot());
        ok(s, "Téléporté au centre de « " + r.id + " ».");
        return 1;
    }
}
