package fr.lapapeterie.worldguard.fabric.mixin;

import com.mojang.brigadier.ParseResults;
import fr.lapapeterie.worldguard.event.Guards;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** blocked-cmds / allowed-cmds (équivalent du CommandEvent de Forge). */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void lpwg$performCommand(ParseResults<CommandSourceStack> parse, String command, CallbackInfoReturnable<Integer> cir) {
        if (parse.getContext().getSource().getEntity() instanceof ServerPlayer p && Guards.server(p.level())
                && !Guards.mayCommand(p, parse.getReader().getString())) cir.setReturnValue(0);
    }
}
