package fr.lapapeterie.worldguard.mixin;

import fr.lapapeterie.worldguard.compat.Context;
import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** fire-spread : un feu dans une région où il est interdit s'éteint ; un feu voisin ne peut rien brûler dedans. */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void lpwg$tickHead(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd, CallbackInfo ci) {
        if (RegionManager.protects(level) && !Protection.natural(level, pos, "fire-spread")) {
            Context.enterInternal();
            try {
                level.removeBlock(pos, false);
            } finally {
                Context.exitInternal();
            }
            ci.cancel();
            return;
        }
        Context.enterFire();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void lpwg$tickReturn(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd, CallbackInfo ci) {
        Context.exitFire();
    }
}
