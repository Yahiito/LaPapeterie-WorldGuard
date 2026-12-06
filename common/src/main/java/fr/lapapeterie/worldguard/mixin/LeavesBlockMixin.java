package fr.lapapeterie.worldguard.mixin;

import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** leaf-decay */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void lpwg$randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd, CallbackInfo ci) {
        if (RegionManager.protects(level) && !Protection.natural(level, pos, "leaf-decay")) ci.cancel();
    }
}
