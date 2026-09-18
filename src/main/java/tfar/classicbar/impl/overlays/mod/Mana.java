package tfar.classicbar.impl.overlays.mod;

import java.util.List;
import java.util.Optional;

import de.cas_ual_ty.spells.capability.ManaHolder;
import de.cas_ual_ty.spells.registers.BuiltInRegisters;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import tfar.classicbar.client.HudRenderContext;
import tfar.classicbar.config.ClassicBarsConfig;
import tfar.classicbar.config.ConfigCache;
import tfar.classicbar.impl.BarOverlayImpl;
import tfar.classicbar.resources.BarIcons;
import tfar.classicbar.util.Color;
import tfar.classicbar.util.ModUtils;

/**
 * ClassicBar overlay for Spells &amp; Shields ({@code spells_and_shields}) mana.
 * <p>
 * Renders the player's mana as a classic-style progress bar:
 * <ul>
 *   <li>Main fill: {@code mana} (blue)</li>
 *   <li>Extra segment appended after the main fill: {@code extraMana} (purple)</li>
 * </ul>
 * Both fill segments are capped at {@code maxMana}: when {@code mana} is already full,
 * bonus extra mana beyond the cap is not drawn (unlike Spells &amp; Shields' own HUD,
 * which renders extra units outside the main bar). The numeric text reports the same
 * capped usable value.
 * Mana values come from the NeoForge data attachment
 * {@link ManaHolder#getManaHolder(net.minecraft.world.entity.LivingEntity)},
 * which is synced to the client by Spells &amp; Shields itself — no custom
 * sync packets are needed.
 * <p>
 * Colors follow {@code general.mana_*_bar_color}: main fill blue (#4062FF), extra-mana
 * segment purple (#A05CE6), and leaking (drained) fill muted green (#77AE88), which the
 * bar switches to while Spells &amp; Shields' leaking effect is active — mirroring the
 * drained sprite that mod swaps in.
 * <p>
 * The icon follows the compat state rule ({@code <bar>[_<state>][_blinking]}):
 * {@code mana_full} normally, {@code mana_extra} while extra mana is held, and
 * {@code mana_leaking} while the leaking effect is active; the {@code _blinking}
 * frames flash whenever Spells &amp; Shields reports a mana change.
 * <p>
 * All Spells &amp; Shields API calls are guarded by {@link ModList#isLoaded(String)}
 * short-circuit checks and wrapped in {@code try-catch(Throwable)} so that a missing
 * or incompatible target build can never crash the HUD (same discipline as
 * {@link Blood} and {@link Thirst}).
 */
public class Mana extends BarOverlayImpl {

    public Mana() {
        super("mana");
    }

    /** Mana data snapshot fetched from the Spells & Shields attachment. */
    private record ManaData(float mana, float extraMana, float maxMana, boolean changedRecently) {
        static final ManaData EMPTY = new ManaData(0, 0, 0, false);

        /** Usable mana = mana + extra mana, capped at maxMana for bar math. */
        float usable() {
            return Math.min(mana + extraMana, maxMana);
        }

        /** Mana held past the cap — Spells & Shields draws these as EXTRA units. */
        boolean hasExtra() {
            return extraMana > 0;
        }
    }

    /**
     * Fetch mana data. Returns {@link ManaData#EMPTY} when the mod is absent,
     * the attachment is not initialized, or any API mismatch occurs.
     */
    private static ManaData getManaData(Player player) {
        if (!ModList.get().isLoaded("spells_and_shields")) {
            return ManaData.EMPTY;
        }
        try {
            Optional<ManaHolder> holder = ManaHolder.getManaHolder(player);
            // changeTime counts down from the last mana change — Spells & Shields' own blink trigger
            return holder
                    .map(m -> new ManaData(m.getMana(), m.getExtraMana(), m.getMaxMana(), m.changeTime > 0))
                    .orElse(ManaData.EMPTY);
        } catch (Throwable t) {
            return ManaData.EMPTY;
        }
    }

    /**
     * Leaking (drained) state: Spells &amp; Shields swaps its mana units for the drained
     * sprite while its leaking effect is active, so the bar and icon follow suit.
     */
    private static boolean isLeaking(Player player) {
        if (!ModList.get().isLoaded("spells_and_shields")) {
            return false;
        }
        try {
            return player.hasEffect(BuiltInRegisters.LEAKING_MOB_EFFECT);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Runtime check: is the mana bar renderable (mod support enabled + mod loaded + mana data present).
     * Also usable by external checks mirroring {@link Blood#isVampireBloodActive(Player)}.
     */
    public static boolean isManaActive(Player player) {
        if (!ClassicBarsConfig.isReservedModSupportEnabled("spells_and_shields")) return false;
        return getManaData(player).maxMana() > 0;
    }

    // ========================================================================
    //  BarOverlayImpl implementation
    // ========================================================================

    @Override
    public boolean shouldRender(Player player) {
        return isManaActive(player);
    }

    @Override
    public void renderBar(HudRenderContext context, GuiGraphics graphics, Player player, int screenWidth, int screenHeight, int vOffset) {
        ManaData data = getManaData(player);
        if (data.maxMana() <= 0) return;

        int xStart = screenWidth / 2 + getHOffset();
        int yStart = screenHeight - vOffset;

        Color.reset();
        renderFullBarBackground(graphics, xStart, yStart);

        double maxMana = data.maxMana();
        double manaWidth = Math.min(BarOverlayImpl.WIDTH, ModUtils.getWidth(data.mana(), maxMana));
        double usableWidth = Math.min(BarOverlayImpl.WIDTH, ModUtils.getWidth(data.usable(), maxMana));

        // main fill: mana (blue)
        Color manaColor = getSecondaryBarColor(0, player);
        applyConfiguredBarColor(manaColor);
        renderPartialBar(graphics, getBarStartX(xStart, manaWidth) + 2, yStart + 2, manaWidth);

        // extra mana segment appended after the main fill (purple)
        double extraWidth = usableWidth - manaWidth;
        if (extraWidth > 0) {
            double extraX;
            if (rightHandSide()) {
                extraX = xStart + BarOverlayImpl.WIDTH - usableWidth;
            } else {
                extraX = xStart + manaWidth;
            }
            applyConfiguredBarColor(getPrimaryBarColor(0, player));
            renderPartialBar(graphics, extraX + 2, yStart + 2, extraWidth);
        }
    }

    @Override
    public void renderText(GuiGraphics graphics, Player player, int width, int height, int vOffset) {
        ManaData data = getManaData(player);
        if (data.maxMana() <= 0) return;
        int baseX = width / 2 + getIconOffset();
        int yStart = height - vOffset;
        textHelper(graphics, baseX, yStart, data.usable(), data.maxMana(),
                getConfiguredTextColor(getSecondaryBarColor(0, player)),
                barSettings.textFormat);
    }

    @Override
    public double getBarWidth(Player player) {
        ManaData data = getManaData(player);
        if (data.maxMana() <= 0) return 0;
        return Math.min(BarOverlayImpl.WIDTH, ModUtils.getWidth(data.usable(), data.maxMana()));
    }

    @Override
    public void renderIcon(GuiGraphics graphics, Player player, int width, int height, int vOffset) {
        ManaData data = getManaData(player);
        int baseX = width / 2 + getIconOffset();
        int yStart = height - vOffset;
        // resolved once per frame: ModUtils evaluates the suppliers twice (count, then draw)
        boolean leaking = isLeaking(player);
        boolean hasExtra = data.hasExtra();
        ModUtils.renderEffectIcons(graphics, baseX, yStart, rightHandSide(), data.changedRecently(), ModUtils.getGuiTicks(),
                BarIcons.MANA_FULL, BarIcons.MANA_FULL_BLINKING,
                List.of(
                        new ModUtils.EffectIcon(() -> hasExtra, BarIcons.MANA_EXTRA, BarIcons.MANA_EXTRA_BLINKING),
                        new ModUtils.EffectIcon(() -> leaking, BarIcons.MANA_LEAKING, BarIcons.MANA_LEAKING_BLINKING)));
    }

    // ========================================================================
    //  Color routing
    // ========================================================================

    /**
     * Extra mana segment color (purple) — appended after the main fill.
     */
    @Override
    public Color getPrimaryBarColor(int index, Player player) {
        return ConfigCache.manaExtra;
    }

    /**
     * Main mana fill color (blue, or muted green while draining).
     */
    @Override
    public Color getSecondaryBarColor(int index, Player player) {
        return isLeaking(player) ? ConfigCache.manaLeaking : ConfigCache.mana;
    }
}
