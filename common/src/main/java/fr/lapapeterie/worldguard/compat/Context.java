package fr.lapapeterie.worldguard.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.jetbrains.annotations.Nullable;

/**
 * Ce qui est en train de se passer sur le thread courant : quel joueur agit (clic, minage),
 * quelle entité est en train de « tiquer », si on est dans un tick de feu, ou dans une opération interne du mod.
 */
public final class Context {
    private static final class State {
        ServerPlayer player;
        int playerDepth;
        Entity actor;
        int fireDepth;
        int internal;
    }

    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);

    private Context() {}

    public static void pushPlayer(ServerPlayer p) {
        State s = STATE.get();
        if (s.playerDepth++ == 0) s.player = p;
    }

    public static void popPlayer() {
        State s = STATE.get();
        if (s.playerDepth > 0 && --s.playerDepth == 0) s.player = null;
    }

    @Nullable
    public static ServerPlayer player() {
        return STATE.get().player;
    }

    /** Renvoie l'acteur précédent, à redonner à {@link #restoreActor}. */
    public static Entity pushActor(Entity e) {
        State s = STATE.get();
        Entity prev = s.actor;
        s.actor = e;
        return prev;
    }

    public static void restoreActor(Entity prev) {
        STATE.get().actor = prev;
    }

    @Nullable
    public static Entity actor() {
        return STATE.get().actor;
    }

    public static void enterFire() {
        STATE.get().fireDepth++;
    }

    public static void exitFire() {
        State s = STATE.get();
        if (s.fireDepth > 0) s.fireDepth--;
    }

    public static boolean inFire() {
        return STATE.get().fireDepth > 0;
    }

    public static void enterInternal() {
        STATE.get().internal++;
    }

    public static void exitInternal() {
        State s = STATE.get();
        if (s.internal > 0) s.internal--;
    }

    public static boolean internal() {
        return STATE.get().internal > 0;
    }

    /** Filet de sécurité au début de chaque tick serveur (si une exception a sauté un « pop »). */
    public static void reset() {
        State s = STATE.get();
        s.player = null;
        s.playerDepth = 0;
        s.actor = null;
        s.fireDepth = 0;
        s.internal = 0;
    }
}
