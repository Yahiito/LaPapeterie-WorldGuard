package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** exp-drops : expérience des blocs cassés (minerais...). */
@Mixin(Block.class)
public abstract class BlockMixin {
    @Inject(method = "popExperience", at = @At("HEAD"), cancellable = true)
    private void lpwg$popExperience(ServerLevel level, BlockPos pos, int amount, CallbackInfo ci) {
        if (Guards.server(level) && !Guards.expDrops(level, pos)) ci.cancel();
    }
}
