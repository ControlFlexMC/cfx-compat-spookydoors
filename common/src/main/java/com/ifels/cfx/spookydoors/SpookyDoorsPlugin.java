package com.ifels.cfx.spookydoors;

import com.ifels.controlflex.api.ControlFlexApi;
import com.ifels.controlflex.api.IActionRegistrar;
import com.ifels.controlflex.api.IControlFlexPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ControlFlex SPI entry point.
 *
 * <p>Two things happen here, in this order:</p>
 * <ol>
 *   <li>the three door actions are declared unbound as plain in-game actions, so they live in the
 *       same lists as every other layer action — which is where their button conflicts are
 *       visible and fixable;</li>
 *   <li>the drag engine is switched on once the API is confirmed new enough to report analog
 *       magnitudes.</li>
 * </ol>
 *
 * <p>Bindings are entirely the player's: they pick a layer whose left stick is free (see the
 * README), which is what keeps the stick from doing double duty. Nothing here seeds a default.</p>
 */
public final class SpookyDoorsPlugin implements IControlFlexPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger(SpookyAction.MOD_ID);

    /**
     * First API release with native action registration ({@code 0.9.2.2}), layer-scoped default
     * bindings and {@link com.ifels.controlflex.api.AnalogValues} ({@code 0.9.2.4}) — without the
     * last one a stick's travel cannot be read at all.
     *
     * <p>The API version cannot express the other half of the requirement: the core must latch a
     * registered action by the mode that fired (control-flex {@code 4058359b5}+). Older cores
     * read that mode from the registration instead, so an action the player bound as HOLD in the
     * binding screen would still report {@code isActive()} for a single tick — and this mod ships
     * no declared default to work around it.</p>
     */
    public static final String MIN_API_VERSION = "0.9.2.4";

    @Override
    public String getModId() {
        return SpookyAction.MOD_ID;
    }

    @Override
    public void onRegisterActions(IActionRegistrar registrar) {
        // Registering against an older API would produce never-active handles (and the action
        // classes would be missing at runtime), so skip the whole set instead.
        if (!requireApiVersion(MIN_API_VERSION)) {
            LOGGER.warn("[{}] ControlFlex API {}+ required for native actions, found {} — "
                            + "door actions not registered",
                    SpookyAction.MOD_ID, MIN_API_VERSION, ControlFlexApi.getApiVersion());
            return;
        }
        SpookyActions.register(registrar);
    }

    @Override
    public void onControlFlexReady() {
        if (!ControlFlexApi.isAvailable()) {
            LOGGER.warn("[{}] ControlFlex API unavailable — door drag disabled", SpookyAction.MOD_ID);
            return;
        }
        if (!requireApiVersion(MIN_API_VERSION)) {
            LOGGER.warn("[{}] ControlFlex API {}+ required (analog magnitudes), found {} — "
                            + "door drag disabled",
                    SpookyAction.MOD_ID, MIN_API_VERSION, ControlFlexApi.getApiVersion());
            return;
        }
        DoorDrag.setEnabled(true);
        LOGGER.info("[{}] door drag ready", SpookyAction.MOD_ID);
    }
}
