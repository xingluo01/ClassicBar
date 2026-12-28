package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import tfar.classicbar.ClassicBar;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Picks the thirst adapter that matches the installed mod and normalizes its failures.
 * <p>
 * Resolution happens once, on first use. It cannot be driven by the mod id alone: Thirst Was Taken
 * and Thirst Was Reclaimed both register as {@code thirst}, so the first adapter whose API classes
 * are actually present wins, in priority order: Tough As Nails keeps its historic first position,
 * then Thirst Was Taken 2 (separate mod id, actively maintained), then the shared-{@code thirst}
 * pair.
 */
public final class ThirstSources {

    private static final List<ThirstSource> CANDIDATES = List.of(
            new ToughAsNailsSource(),
            new ThirstTaken2Source(),
            new ThirstTakenSource(),
            new ThirstReclaimedSource()
    );

    /** One report per failing class or adapter: a fully silent catch hides upstream signature drift. */
    private static final Set<String> REPORTED_FAILURES = ConcurrentHashMap.newKeySet();

    private static volatile ThirstSource resolved;
    private static volatile boolean resolutionDone;

    private ThirstSources() {
    }

    /**
     * @return normalized thirst data, or {@code null} when no supported thirst mod serves the player
     */
    public static ThirstData read(Player player) {
        ThirstSource source = current();
        return source == null ? null : source.read(player);
    }

    /**
     * @return drink preview data, or {@code null} when no adapter offers one for this item
     */
    public static ThirstData previewDrink(ItemStack stack) {
        ThirstSource source = current();
        return source == null ? null : source.previewDrink(stack);
    }

    /**
     * @return the active adapter, or {@code null} when none of the supported thirst mods is installed
     */
    public static ThirstSource current() {
        if (resolutionDone) {
            return resolved;
        }
        synchronized (ThirstSources.class) {
            if (!resolutionDone) {
                resolved = resolveCandidates();
                resolutionDone = true;
            }
        }
        return resolved;
    }

    static void noteProbeFailure(String className, Throwable cause) {
        noteOnce("probe:" + className, "loading " + className, cause);
    }

    static void noteReadFailure(String sourceId, Throwable cause) {
        noteOnce("read:" + sourceId, "reading thirst data through " + sourceId, cause);
    }

    private static ThirstSource resolveCandidates() {
        for (ThirstSource candidate : CANDIDATES) {
            if (candidate.isPresent()) {
                ClassicBar.logger.info("Thirst compat: using {} adapter", candidate.id());
                return candidate;
            }
        }
        // A loaded thirst mod whose API matches nothing is the signal that upstream changed its layout.
        if (ModList.get().isLoaded("thirst") || ModList.get().isLoaded("thirstwastaken2") || ModList.get().isLoaded("toughasnails")) {
            ClassicBar.logger.warn("Thirst compat: a thirst mod is loaded but no supported API matched; the thirst bar stays inactive");
        } else {
            ClassicBar.logger.info("Thirst compat: no supported thirst mod detected; the thirst bar stays inactive");
        }
        return null;
    }

    private static void noteOnce(String key, String action, Throwable cause) {
        if (!REPORTED_FAILURES.add(key)) {
            return;
        }
        ClassicBar.logger.warn("Thirst compat: {} failed ({}); treating the thirst bar as inactive", action, cause.toString());
    }
}
