package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** mob-spawning : apparitions naturelles, générateurs, génération des chunks. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "checkSpawnRules", at = @At("HEAD"), cancellable = true)
    private void lpwg$checkSpawnRules(LevelAccessor accessor, MobSpawnType type, CallbackInfoReturnable<Boolean> cir) {
        Mob self = (Mob) (Object) this;
        Level l = self.level();
        if (Guards.server(l) && !Guards.mobSpawning(l, self.blockPosition(), type)) cir.setReturnValue(false);
    }
}
