package fr.lapapeterie.worldguard.compat;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Polygonal2DRegion;
import com.sk89q.worldedit.regions.RegionSelector;
import com.sk89q.worldedit.regions.selector.CuboidRegionSelector;
import com.sk89q.worldedit.regions.selector.Polygonal2DRegionSelector;
import com.sk89q.worldedit.world.World;
import fr.lapapeterie.worldguard.compat.Selection.NoSelection;
import fr.lapapeterie.worldguard.region.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Pont avec WorldEdit : les régions se dessinent avec la sélection WorldEdit du joueur
 * (//wand, //pos1, //pos2, //hpos1, //expand, //sel poly...), comme avec le plugin WorldGuard.
 */
public final class WorldEditSelection {
    private WorldEditSelection() {}

    /** Conversion joueur / monde vers WorldEdit : propre au loader, installée seulement si WorldEdit est présent. */
    public interface Adapter {
        com.sk89q.worldedit.entity.Player player(ServerPlayer p);

        World world(ServerLevel l);
    }


    private static LocalSession session(ServerPlayer p) {
        var fp = Selection.adapter.player(p);
        return WorldEdit.getInstance().getSessionManager().get(fp);
    }

    /** Applique la sélection WorldEdit du joueur à la région (cuboïde ou polygone). Renvoie une remarque ou null. */
    public static String apply(ServerPlayer p, Region r) throws NoSelection {
        World w = Selection.adapter.world((ServerLevel) p.level());
        com.sk89q.worldedit.regions.Region sel;
        try {
            sel = session(p).getSelection(w);
        } catch (IncompleteRegionException e) {
            throw new NoSelection("Faites d'abord une sélection WorldEdit dans cette dimension : //wand, puis clic gauche et clic droit (ou //sel poly).");
        }
        if (sel instanceof Polygonal2DRegion poly) {
            List<int[]> pts = new ArrayList<>();
            for (BlockVector2 v : poly.getPoints()) pts.add(new int[]{v.getX(), v.getZ()});
            if (pts.size() < 3) throw new NoSelection("Un polygone a besoin d'au moins 3 points.");
            r.setPolygon(pts, poly.getMinimumY(), poly.getMaximumY());
            return null;
        }
        BlockVector3 a = sel.getMinimumPoint(), b = sel.getMaximumPoint();
        r.setBounds(new BlockPos(a.getX(), a.getY(), a.getZ()), new BlockPos(b.getX(), b.getY(), b.getZ()));
        return sel instanceof CuboidRegion ? null
                : "Forme WorldEdit non gérée (" + sel.getClass().getSimpleName() + ") : la région prend la boîte qui l'englobe.";
    }

    /** Charge la région dans la sélection WorldEdit du joueur (contour visible avec WorldEdit CUI). */
    public static void select(ServerPlayer p, Region r) {
        World w = Selection.adapter.world((ServerLevel) p.level());
        RegionSelector sel;
        if (r.isPolygon()) {
            List<BlockVector2> pts = new ArrayList<>();
            for (int[] pt : r.points) pts.add(BlockVector2.at(pt[0], pt[1]));
            sel = new Polygonal2DRegionSelector(w, pts, r.minY, r.maxY);
        } else {
            sel = new CuboidRegionSelector(w, BlockVector3.at(r.minX, r.minY, r.minZ), BlockVector3.at(r.maxX, r.maxY, r.maxZ));
        }
        LocalSession s = session(p);
        s.setRegionSelector(w, sel);
        s.dispatchCUISelection(Selection.adapter.player(p));
    }
}
