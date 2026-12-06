package fr.lapapeterie.worldguard.mixin;

import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** water-flow, lava-flow, et &lt;mod&gt;:grief pour les fluides des mods. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @Inject(method = "canSpreadTo", at = @At("HEAD"), cancellable = true)
    private void lpwg$canSpreadTo(BlockGetter getter, BlockPos from, BlockState fromState, Direction dir, BlockPos to,
                                  BlockState toState, FluidState toFluid, Fluid fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!(getter instanceof Level level) || level.isClientSide || !RegionManager.protects(level)) return;
        ResourceLocation k = BuiltInRegistries.FLUID.getKey(fluid);
        String ns = k == null ? "minecraft" : k.getNamespace();
        boolean ok;
        if (!ns.equals("minecraft")) ok = Protection.natural(level, to, ns + ":grief", "*:grief");
        else if (fluid.defaultFluidState().is(FluidTags.LAVA)) ok = Protection.natural(level, to, "lava-flow");
        else ok = Protection.natural(level, to, "water-flow");
        if (!ok) cir.setReturnValue(false);
    }
}
