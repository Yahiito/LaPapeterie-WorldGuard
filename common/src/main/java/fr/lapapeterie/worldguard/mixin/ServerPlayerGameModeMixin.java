package fr.lapapeterie.worldguard.mixin;

import fr.lapapeterie.worldguard.compat.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pendant qu'un joueur clique / mine, les blocs modifiés (même par le code d'un mod) sont attribués à ce joueur. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void lpwg$useOnHead(ServerPlayer p, Level l, ItemStack s, InteractionHand h, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        Context.pushPlayer(p);
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void lpwg$useOnReturn(ServerPlayer p, Level l, ItemStack s, InteractionHand h, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        Context.popPlayer();
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void lpwg$useHead(ServerPlayer p, Level l, ItemStack s, InteractionHand h, CallbackInfoReturnable<InteractionResult> cir) {
        Context.pushPlayer(p);
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void lpwg$useReturn(ServerPlayer p, Level l, ItemStack s, InteractionHand h, CallbackInfoReturnable<InteractionResult> cir) {
        Context.popPlayer();
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void lpwg$breakHead(BlockPos pos, ServerboundPlayerActionPacket.Action a, Direction d, int y, int seq, CallbackInfo ci) {
        Context.pushPlayer(this.player);
    }

    @Inject(method = "handleBlockBreakAction", at = @At("RETURN"))
    private void lpwg$breakReturn(BlockPos pos, ServerboundPlayerActionPacket.Action a, Direction d, int y, int seq, CallbackInfo ci) {
        Context.popPlayer();
    }
}
