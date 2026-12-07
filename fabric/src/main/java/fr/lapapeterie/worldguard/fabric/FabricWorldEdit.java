package fr.lapapeterie.worldguard.fabric;

import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.fabric.FabricAdapter;
import com.sk89q.worldedit.world.World;
import fr.lapapeterie.worldguard.compat.WorldEditSelection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Pont WorldEdit pour Fabric : chargé seulement si WorldEdit est installé. */
final class FabricWorldEdit implements WorldEditSelection.Adapter {
    @Override
    public Player player(ServerPlayer p) {
        return FabricAdapter.adaptPlayer(p);
    }

    @Override
    public World world(ServerLevel l) {
        return FabricAdapter.adapt(l);
    }
}
