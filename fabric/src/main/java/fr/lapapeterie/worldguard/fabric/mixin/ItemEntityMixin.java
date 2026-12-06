package fr.lapapeterie.worldguard.fabric.mixin;

import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** item-pickup */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void lpwg$playerTouch(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p && Guards.server(p.level())
                && !Guards.mayPickup(p, ((ItemEntity) (Object) this).blockPosition())) ci.cancel();
    }
}
