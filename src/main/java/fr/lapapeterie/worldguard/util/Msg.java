package fr.lapapeterie.worldguard.util;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Msg {
    private static final Map<UUID, Long> LAST_DENY = new ConcurrentHashMap<>();

    private Msg() {}

    public static MutableComponent prefix() {
        return Component.literal("[Région] ").withStyle(ChatFormatting.DARK_GREEN);
    }

    public static Component ok(String s) {
        return prefix().append(Component.literal(s).withStyle(ChatFormatting.GREEN));
    }

    public static Component info(String s) {
        return prefix().append(Component.literal(s).withStyle(ChatFormatting.GRAY));
    }

    public static Component err(String s) {
        return prefix().append(Component.literal(s).withStyle(ChatFormatting.RED));
    }

    public static void ok(CommandSourceStack src, String s) {
        src.sendSuccess(() -> ok(s), false);
    }

    public static void info(CommandSourceStack src, String s) {
        src.sendSuccess(() -> info(s), false);
    }

    public static int fail(CommandSourceStack src, String s) {
        src.sendFailure(Component.literal(s));
        return 0;
    }

    /** Message « interdit » limité à un par seconde et par joueur. */
    public static void deny(ServerPlayer p, String s) {
        long now = System.currentTimeMillis();
        Long last = LAST_DENY.get(p.getUUID());
        if (last != null && now - last < 1000) return;
        LAST_DENY.put(p.getUUID(), now);
        p.sendSystemMessage(Component.literal("Hé ! ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(s).withStyle(ChatFormatting.RED).withStyle(st -> st.withBold(false))));
    }

    /** Remplace les codes couleur &a, &l... par des §. */
    public static String colors(String s) {
        return s == null ? "" : s.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
    }
}
