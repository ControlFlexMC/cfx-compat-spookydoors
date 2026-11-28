package com.ifels.cfx.spookydoors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ifels.controlflex.api.ActionLayer;
import com.ifels.controlflex.api.ActionRegistration;
import com.ifels.controlflex.api.TriggerMode;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The door actions are plain in-game actions with no bindings of their own.
 *
 * <p>Both halves matter. No {@code groupModId}, because core treats a grouped action as
 * context-scoped and drops it from the global layer pages — fine for a vehicle's throttle while
 * driving, wrong for actions that share a normal game layer with everything else and can collide
 * on any button there. No default binding either: the player picks a layer whose left stick is
 * free, so the stick never drives movement and the door at once.</p>
 */
class SpookyActionsTest {

    @Test
    void actionsAreRegisteredWithoutADefaultBinding() {
        for (SpookyAction action : SpookyAction.values()) {
            ActionRegistration registration = SpookyActions.registration(action);
            assertNull(registration.defaultBinding(), action.name());
        }
    }

    @Test
    void actionsAreGloballyVisibleInGameActions() {
        for (SpookyAction action : SpookyAction.values()) {
            ActionRegistration registration = SpookyActions.registration(action);
            // A non-empty group makes isContextScopedAction() true, and core hides those from
            // layer pages, the overview and the add pickers — the places a button conflict has to
            // be visible.
            String group = registration.groupModId();
            assertTrue(group == null || group.isEmpty(), action.name() + " grouped as " + group);
            assertEquals(EnumSet.of(ActionLayer.IN_GAME), registration.layers(), action.name());
            assertTrue(registration.targetClasses().isEmpty(), action.name());
        }
    }

    @Test
    void actionIdsLiveInTheBridgeNamespace() {
        for (SpookyAction action : SpookyAction.values()) {
            assertTrue(action.actionId().startsWith(SpookyAction.MOD_ID + ":"),
                    action.actionId());
        }
    }

    @Test
    void holdStyleModesStepEveryTickAndOneShotsStepOnce() {
        // The step size differs by mode (5% vs 15%), so this classification decides how far a
        // press moves the door. Latching modes belong with the held ones: the action stays active
        // until it is turned off, and the door has to keep moving for that whole time.
        for (TriggerMode mode : new TriggerMode[]{
                TriggerMode.HOLD, TriggerMode.DELAY_HOLD, TriggerMode.LONG_HOLD,
                TriggerMode.DOUBLE_HOLD, TriggerMode.TOGGLE, TriggerMode.DOUBLE_TOGGLE}) {
            assertTrue(SpookyActions.isHoldLike(mode), mode.name());
        }
        for (TriggerMode mode : new TriggerMode[]{
                TriggerMode.PRESS, TriggerMode.RELEASE, TriggerMode.TAP, TriggerMode.DELAY_PRESS,
                TriggerMode.LONG_PRESS, TriggerMode.DOUBLE_PRESS, TriggerMode.DOUBLE_TAP}) {
            assertFalse(SpookyActions.isHoldLike(mode), mode.name());
        }
    }

    @Test
    void bundledConfigAttributesExactlyTheDeclaredActions() throws Exception {
        JsonObject root = readConfig();
        // The config describes Spooky Doors, and is gated on this bridge being installed.
        assertEquals("spookydoors", root.get("mod_id").getAsString());
        assertEquals("cfx_compat_spookydoors", root.getAsJsonArray("dependencies")
                .get(0).getAsJsonObject().get("mod_id").getAsString());

        JsonObject entry = root.getAsJsonArray("mod_versions").get(0).getAsJsonObject();
        assertEquals("", entry.get("version").getAsString(),
                "one entry should match every Spooky Doors version");

        Set<String> listed = new LinkedHashSet<String>();
        for (JsonElement id : entry.getAsJsonArray("cfxActions")) {
            listed.add(id.getAsString());
        }
        Set<String> declared = new LinkedHashSet<String>();
        for (SpookyAction action : SpookyAction.values()) {
            declared.add(action.actionId());
        }
        // A missing id loses its card entry; a stale one points at something this mod no longer
        // registers.
        assertEquals(declared, listed);
    }

    private static JsonObject readConfig() throws Exception {
        String path = "/assets/cfx_compat_spookydoors/compat/"
                + SpookyDoorsPlugin.COMPAT_FILE_NAME;
        try (InputStream in = SpookyActionsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "bundled compat config missing: " + path);
            return JsonParser.parseReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
