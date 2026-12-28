package tfar.classicbar.impl.overlays.mod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import tfar.classicbar.client.HudRenderContext;
import tfar.classicbar.compat.ModCompat;
import tfar.classicbar.config.ClassicBarsConfig;
import tfar.classicbar.config.ConfigCache;
import tfar.classicbar.impl.BarOverlayImpl;
import tfar.classicbar.resources.BarIcons;
import tfar.classicbar.util.Color;
import tfar.classicbar.util.ModUtils;

/**
 * ClassicBar overlay for third-party mod thirst/hydration systems.
 * <p>
 * Renders the player's thirst level and hydration as classic-style progress bars, replacing the
 * vanilla food bar while a thirst system is active.
 *
 * <h3>Adapter routing</h3>
 * Upstream API calls are isolated behind {@link ThirstSources}, which resolves a single
 * {@link ThirstSource} for the installed mod:
 * <ul>
 *   <li>Tough As Nails ({@code toughasnails}) — checked first</li>
 *   <li>Thirst Was Taken 2 ({@code thirstwastaken2}, public API class {@code ThirstApi})</li>
 *   <li>Thirst Was Taken ({@code thirst}, package {@code dev.ghen.thirst})</li>
 *   <li>Thirst Was Reclaimed ({@code thirst}, package {@code cn.mlus.thirst})</li>
 * </ul>
 * Thirst Was Taken and Thirst Was Reclaimed share the mod id {@code thirst}, so the adapter is chosen
 * by probing their API classes rather than by mod id. Keep this class free of upstream types: an
 * unguarded reference fails during class initialization, where the adapter's own failure handling no
 * longer applies.
 */
public class Thirst extends BarOverlayImpl {

    public Thirst() {
        super("thirst_level");
    }

    /** Consumption flash tracking */
    private double lastThirstLevel = 0;
    private long thirstUpdateCounter = 0;

    // ========================================================================
    //  Adapter routing (detection rules live in ThirstSources)
    // ========================================================================

    /**
     * @return thirst data of the active adapter, or {@link ThirstData#EMPTY} when none serves the player
     */
    private static ThirstData getThirstData(Player player) {
        ThirstData data = ThirstSources.read(player);
        return data == null ? ThirstData.EMPTY : data;
    }

    /**
     * Runtime check used by {@link #shouldRender}: the player is backed by a thirst system that the
     * active adapter can read.
     */
    public static boolean isThirstActive(Player player) {
        return ThirstSources.read(player) != null;
    }

    // ========================================================================
    //  BarOverlayImpl implementation
    // ========================================================================

    @Override
    public boolean shouldRender(Player player) {
        return isThirstActive(player);
    }

    @Override
    public void renderBar(HudRenderContext context, GuiGraphics graphics, Player player, int screenWidth, int screenHeight, int vOffset) {
        ThirstData data = getThirstData(player);
        double thirst = data.thirst();
        double maxThirst = BarOverlayImpl.MAX_STAT;
        double hydration = data.hydration();

        double barWidthT = getBarWidth(player);
        double barWidthH = 0; // widen scope for drink preview

        // detect thirst decrease → trigger icon flash
        int updateCounter = context.getGuiTicks();
        if (thirst < lastThirstLevel) {
            thirstUpdateCounter = updateCounter + 2;
        }
        lastThirstLevel = thirst;

        int xStart = screenWidth / 2 + getHOffset();
        int yStart = screenHeight - vOffset;

        // background
        Color.reset();
        renderFullBarBackground(graphics, xStart, yStart);

        // main bar: thirst value
        Color thirstColor = getSecondaryBarColor(0, player);
        Color hydrationColor = getPrimaryBarColor(0, player);

        double f = xStart + (rightHandSide() ? BarOverlayImpl.WIDTH - barWidthT : 0);
        applyConfiguredBarColor(thirstColor);
        renderPartialBar(graphics, f + 2, yStart + 2, barWidthT);

        // sub-bar: hydration value (rendered atop main bar, similar to saturation on hunger)
        if (hydration > 0 && ClassicBarsConfig.showHydrationBar.get()) {
            barWidthH = ModUtils.getWidth(hydration, maxThirst);
            f = xStart + (rightHandSide() ? BarOverlayImpl.WIDTH - barWidthH : 0);
            applyConfiguredBarColor(hydrationColor);
            renderPartialBar(graphics, f + 2, yStart + 2, barWidthH);
        }

        // --- Drink preview ---
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !ConfigCache.showHeldDrinkOverlay) {
            return;
        }
        ThirstData preview = ThirstSources.previewDrink(held);
        if (preview == null) {
            return;
        }

        int currentThirstVal = data.thirst();
        int newThirstVal = Math.min((int) maxThirst, currentThirstVal + preview.thirst());
        double thirstPreview = Math.max(0, newThirstVal - currentThirstVal);

        double cappedCurrentQuenched = Math.min(BarOverlayImpl.MAX_STAT, data.hydration());
        double cappedNewQuenched = Math.min(BarOverlayImpl.MAX_STAT, cappedCurrentQuenched + preview.hydration());
        double quenchedPreview = Math.max(0, cappedNewQuenched - cappedCurrentQuenched);

        if (thirstPreview <= 0 && quenchedPreview <= 0) {
            return;
        }

        float breath = ModUtils.getBreathingAlpha(context.getGuiTicks());
        renderPreviewBar(graphics, thirstPreview, maxThirst, barWidthT, thirstColor, breath, xStart, yStart);
        renderPreviewBar(graphics, quenchedPreview, maxThirst, barWidthH, hydrationColor, breath, xStart, yStart);
        renderWhitePreviewOverlay(graphics, thirstPreview, quenchedPreview, maxThirst, barWidthT, breath, xStart, yStart);
    }

    @Override
    public void renderText(GuiGraphics graphics, Player player, int width, int height, int vOffset) {
        ThirstData data = getThirstData(player);
        int baseX = width / 2 + getIconOffset();
        int yStart = height - vOffset;

        // Calculate effect icon count to adjust text position
        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        boolean hasNourishment = ModCompat.hasNourishment(player) && ConfigCache.enableNourishmentCompat;
        int effectCount = 0;
        if (hasHunger) effectCount++;
        if (hasNourishment) effectCount++;

        // Text follows the end of icon stack
        int textX;
        if (rightHandSide()) {
            textX = baseX + effectCount * 4;
        } else {
            textX = baseX - effectCount * 4;
        }

        boolean hasDebuff = hasHunger || player.hasEffect(MobEffects.POISON);
        textHelper(graphics, textX, yStart, data.thirst(), 20,
                getConfiguredTextColor(hasDebuff ? ConfigCache.thirstDebuff : ConfigCache.thirst),
                barSettings.textFormat);
    }

    @Override
    public double getBarWidth(Player player) {
        ThirstData data = getThirstData(player);
        return Math.min(BarOverlayImpl.WIDTH, ModUtils.getWidth(data.thirst(), BarOverlayImpl.MAX_STAT));
    }

    @Override
    public void renderIcon(GuiGraphics graphics, Player player, int width, int height, int vOffset) {
        int baseX = width / 2 + getIconOffset();
        int yStart = height - vOffset;
        int guiTicks = ModUtils.getGuiTicks();

        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        boolean hasNourishment = ModCompat.hasNourishment(player) && ConfigCache.enableNourishmentCompat;

        boolean baseFlashing = thirstUpdateCounter > (long) guiTicks;

        ModUtils.renderEffectIcons(graphics, baseX, yStart, rightHandSide(), baseFlashing, guiTicks,
            BarIcons.THIRST, BarIcons.THIRST_BLINKING,
            List.of(
                new ModUtils.EffectIcon(() -> hasNourishment, BarIcons.THIRST_NOURISHMENT, BarIcons.THIRST_NOURISHMENT),
                new ModUtils.EffectIcon(() -> hasHunger, BarIcons.THIRST_HUNGER, BarIcons.THIRST_HUNGER_BLINKING)
            )
        );
    }

    // ========================================================================
    //  Color routing
    // ========================================================================

    /**
     * Hydration bar color — rendered as sub-bar atop the main bar.
     * Mirrors Hunger's {@code getPrimaryBarColor} saturation color pattern.
     */
    @Override
    public Color getPrimaryBarColor(int index, Player player) {
        boolean hasDebuff = player.hasEffect(MobEffects.HUNGER) || player.hasEffect(MobEffects.POISON);
        return hasDebuff ? ConfigCache.hydrationDebuff : ConfigCache.hydration;
    }

    /**
     * Thirst bar color — main bar color.
     * Mirrors Hunger's {@code getSecondaryBarColor} hunger color pattern.
     */
    @Override
    public Color getSecondaryBarColor(int index, Player player) {
        boolean hasDebuff = player.hasEffect(MobEffects.HUNGER) || player.hasEffect(MobEffects.POISON);
        return hasDebuff ? ConfigCache.thirstDebuff : ConfigCache.thirst;
    }
}
