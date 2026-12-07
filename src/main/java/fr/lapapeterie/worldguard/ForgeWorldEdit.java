package fr.lapapeterie.worldguard;

import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.forge.ForgeAdapter;
import com.sk89q.worldedit.world.World;
import fr.lapapeterie.worldguard.compat.WorldEditSelection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Pont WorldEdit pour Forge : chargé seulement si WorldEdit est installé. */
final class ForgeWorldEdit implements WorldEditSelection.Adapter {
    @Override
    public Player player(ServerPlayer p) {
        return ForgeAdapter.adaptPlayer(p);
    }

    @Override
    public World world(ServerLevel l) {
        return ForgeAdapter.adapt(l);
    }
}
