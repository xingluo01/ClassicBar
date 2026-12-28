package tfar.classicbar.client;

final class VanillaLayerCancellationPolicy {

    private VanillaLayerCancellationPolicy() {
    }

    /**
     * Creative/spectator keep only player-state-independent overlays.
     * <p>
     * Vanilla gates the survival HUD on {@code gameMode.canHurtPlayer()}, so health, armor,
     * food and air are hidden in those modes. {@code VEHICLE_HEALTH} is only gated on
     * {@code !options.hideGui} and still renders, so the mount bar must keep being drawn.
     */
    static boolean rendersInRestrictedMode(String overlayId) {
        return "health_mount".equals(overlayId);
    }

    static boolean rendersClassicBar(String modeName) {
        return !isDisabled(modeName);
    }

    static boolean shouldCancelIndependentVanillaLayer(String modeName, boolean activeInLayout, boolean shouldRender) {
        return isOverride(modeName) && activeInLayout && shouldRender;
    }

    static boolean shouldCancelSharedPlayerHealth(String healthMode, boolean healthActiveInLayout, boolean healthShouldRender,
                                                  String absorptionMode, boolean absorptionActiveInLayout, boolean absorptionShouldRender) {
        if (!shouldCancelIndependentVanillaLayer(healthMode, healthActiveInLayout, healthShouldRender)) {
            return false;
        }

        if (!absorptionShouldRender) {
            return true;
        }

        // if ClassicBar renders absorption bar (non-DISABLED, in layout), safe to cancel entire vanilla layer
        return !isDisabled(absorptionMode) && absorptionActiveInLayout;
    }

    private static boolean isOverride(String modeName) {
        return "OVERRIDE".equals(modeName);
    }

    private static boolean isDisabled(String modeName) {
        return "DISABLED".equals(modeName);
    }
}
