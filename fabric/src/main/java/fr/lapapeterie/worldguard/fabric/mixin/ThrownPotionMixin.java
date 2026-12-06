package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** potion-splash */
@Mixin(ThrownPotion.class)
public abstract class ThrownPotionMixin {
    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void lpwg$onHit(HitResult hit, CallbackInfo ci) {
        ThrownPotion self = (ThrownPotion) (Object) this;
        if (self.getOwner() instanceof ServerPlayer p && Guards.server(self.level())
                && !Guards.potionSplash(p, self.level(), self.blockPosition())) {
            self.discard();
            ci.cancel();
        }
    }
}
