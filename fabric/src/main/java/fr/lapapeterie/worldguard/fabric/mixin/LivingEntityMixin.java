package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** exp-drops : expérience des créatures tuées. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "dropExperience", at = @At("HEAD"), cancellable = true)
    private void lpwg$dropExperience(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Guards.server(self.level()) && !Guards.expDrops(self.level(), self.blockPosition())) ci.cancel();
    }
}
