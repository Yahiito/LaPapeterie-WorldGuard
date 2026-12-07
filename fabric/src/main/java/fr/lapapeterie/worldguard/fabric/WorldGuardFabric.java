package fr.lapapeterie.worldguard.fabric;

import fr.lapapeterie.worldguard.Platform;
import fr.lapapeterie.worldguard.command.RegionCommands;
import fr.lapapeterie.worldguard.compat.Context;
import fr.lapapeterie.worldguard.event.Guards;
import fr.lapapeterie.worldguard.event.PlayerTracker;
import fr.lapapeterie.worldguard.perm.Perms;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;

/**
 * La Papeterie - WorldGuard pour Fabric 1.20.1 : branche les événements Fabric API (et les mixins de fabric.mixin)
 * sur les protections communes ({@link Guards}).
 */
public class WorldGuardFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Platform.Holder.INSTANCE = new FabricPlatform();
        if (FabricLoader.getInstance().isModLoaded("worldedit")) fr.lapapeterie.worldguard.compat.Selection.adapter = new FabricWorldEdit();

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            Perms.init();
            RegionManager.load(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> RegionManager.unload());
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> RegionCommands.register(d));
        // Filet de sécurité, puis entrée / sortie des régions.
        ServerTickEvents.START_SERVER_TICK.register(server -> Context.reset());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) PlayerTracker.tick(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> PlayerTracker.logout(h.getPlayer().getUUID()));

        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) ->
                !(player instanceof ServerPlayer p) || !Guards.server(level) || Guards.mayBreak(p, level, pos, state));

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(player instanceof ServerPlayer p) || !Guards.server(level)) return InteractionResult.PASS;
            Guards.Use u = Guards.useBlock(p, level, hit.getBlockPos(), p.getItemInHand(hand),
                    () -> level.getBlockEntity(hit.getBlockPos()) instanceof Container);
            return u.block() && u.item() ? InteractionResult.PASS : InteractionResult.FAIL;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player instanceof ServerPlayer p && Guards.server(level) && !Guards.useItem(p, level, p.getItemInHand(hand))) {
                return InteractionResultHolder.fail(p.getItemInHand(hand));
            }
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        });
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) ->
                player instanceof ServerPlayer p && Guards.server(level) && !Guards.mayAttack(p, target)
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) ->
                player instanceof ServerPlayer p && Guards.server(level) && !Guards.mayInteract(p, target)
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !Guards.server(entity.level()) || Guards.mayDamage(entity, source));
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) ->
                player instanceof ServerPlayer p && Guards.server(p.level()) && !Guards.maySleep(p, pos)
                        ? Player.BedSleepingProblem.OTHER_PROBLEM : null);
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((msg, sender, params) ->
                !Guards.server(sender.level()) || Guards.mayChat(sender));
    }
}
