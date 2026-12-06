package fr.lapapeterie.worldguard.compat;

import fr.lapapeterie.worldguard.region.Flags;
import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.RegionManager;
import fr.lapapeterie.worldguard.region.RegionSet;
import fr.lapapeterie.worldguard.util.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import fr.lapapeterie.worldguard.Platform;

import org.jetbrains.annotations.Nullable;

/**
 * Appelé (par mixin) avant CHAQUE Level.setBlock / destroyBlock côté serveur : c'est ce qui permet de protéger
 * les régions contre n'importe quel mod, même ceux qui ne déclenchent aucun événement Forge.
 */
public final class BlockGuard {
    private BlockGuard() {}

    public static boolean maySet(Level level, BlockPos pos, BlockState newState, @Nullable Entity cause) {
        if (!(level instanceof ServerLevel) || Context.internal()) return true;
        if (!RegionManager.protects(level)) return true;
        RegionSet set = RegionManager.at(level, pos);
        if (set.isEmpty()) return true;
        BlockState old = level.getBlockState(pos);
        // Simple changement d'état (porte ouverte, four allumé, culture qui pousse) : ce n'est pas une modification.
        if (old.getBlock() == newState.getBlock()) return true;
        if (old.isAir() && newState.isAir()) return true;

        ServerPlayer p = Context.player();
        if (p == null && cause instanceof ServerPlayer sp) p = sp;
        if (p != null && !Platform.get().isFake(p)) {
            String[] chain;
            if (newState.isAir()) {
                chain = Flags.modChain(Attribution.ns(old.getBlock()), "break", "block-break", "build");
            } else if (newState.getBlock() instanceof BaseFireBlock) {
                chain = new String[]{"lighter", "block-place", "build"};
            } else {
                chain = Flags.modChain(Attribution.ns(newState.getBlock()), "place", "block-place", "build");
            }
            if (!Protection.player(p, set, true, chain)) {
                Msg.deny(p, "Vous ne pouvez pas modifier ce bloc ici.");
                return false;
            }
            return true;
        }

        if (Context.inFire()) return Protection.natural(set, "fire-spread");

        String mod = Attribution.current(cause);
        if (mod == null) return true;
        return Protection.natural(set, mod + ":grief", "*:grief");
    }
}
