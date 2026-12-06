package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ChorusFruitItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** chorus-fruit-teleport : départ et arrivée de chaque essai de téléportation. */
@Mixin(ChorusFruitItem.class)
public abstract class ChorusFruitItemMixin {
    @Redirect(method = "finishUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;randomTeleport(DDDZ)Z"))
    private boolean lpwg$teleport(LivingEntity e, double x, double y, double z, boolean particles) {
        if (e instanceof ServerPlayer p && Guards.server(p.level()) && !Guards.mayChorus(p, BlockPos.containing(x, y, z))) return false;
        return e.randomTeleport(x, y, z, particles);
    }
}
