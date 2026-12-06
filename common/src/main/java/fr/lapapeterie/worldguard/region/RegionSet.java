package fr.lapapeterie.worldguard.region;

import java.util.List;

/** Les régions qui contiennent une position : triées par priorité décroissante, plus la région globale. */
public record RegionSet(List<Region> regions, Region global) {
    public static final RegionSet EMPTY = new RegionSet(List.of(), null);

    public boolean isEmpty() {
        return regions.isEmpty() && (global == null || (global.flags.isEmpty()));
    }
}
