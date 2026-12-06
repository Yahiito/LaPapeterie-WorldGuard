package fr.lapapeterie.worldguard.mixin;

import fr.lapapeterie.worldguard.compat.BlockGuard;
import fr.lapapeterie.worldguard.compat.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayDeque;
import java.util.function.Consumer;

@Mixin(Level.class)
public abstract class LevelMixin {
    @Unique
    private static final ThreadLocal<ArrayDeque<Object>> lpwg$actors = ThreadLocal.withInitial(ArrayDeque::new);
    @Unique
    private static final Object lpwg$NONE = new Object();

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void lpwg$setBlock(BlockPos pos, BlockState state, int flags, int recursion, CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide && !BlockGuard.maySet(self, pos, state, null)) cir.setReturnValue(false);
    }

    /** destroyBlock lâche les objets AVANT setBlock : il faut bloquer ici pour éviter toute duplication. */
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void lpwg$destroyBlock(BlockPos pos, boolean drop, Entity entity, int recursion, CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide && !BlockGuard.maySet(self, pos, Blocks.AIR.defaultBlockState(), entity)) cir.setReturnValue(false);
    }

    /** L'entité qui tique devient « l'acteur » des modifications de blocs faites pendant son tick. */
    @Inject(method = "guardEntityTick", at = @At("HEAD"))
    private void lpwg$tickHead(Consumer<Entity> consumer, Entity entity, CallbackInfo ci) {
        Entity prev = Context.pushActor(entity);
        lpwg$actors.get().push(prev == null ? lpwg$NONE : prev);
    }

    @Inject(method = "guardEntityTick", at = @At("RETURN"))
    private void lpwg$tickReturn(Consumer<Entity> consumer, Entity entity, CallbackInfo ci) {
        ArrayDeque<Object> d = lpwg$actors.get();
        Object prev = d.isEmpty() ? lpwg$NONE : d.pop();
        Context.restoreActor(prev == lpwg$NONE ? null : (Entity) prev);
    }
}
