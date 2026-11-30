package com.ifels.cfx.spookydoors;

import com.ifels.cfx.spookydoors.mixin.MouseHandlerAccessor;
import com.ifels.controlflex.api.AnalogValues;
import com.ifels.controlflex.api.ButtonName;
import com.ifels.controlflex.api.ControlFlexApi;
import com.ifels.controlflex.api.IActionBindingInfo;
import com.ifels.controlflex.api.IActionBindingProvider;
import com.ifels.controlflex.api.IControllerState;
import com.ifels.controlflex.api.IInputProvider;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;

/**
 * Turns the grab hold into Spooky Doors' own mouse gesture.
 *
 * <p>Spooky Doors has no API for "operate this door": it listens on {@code MouseHandler.onPress}
 * and {@code MouseHandler.onMove}. So this bridge does exactly what a player's mouse would do —
 * press use, accumulate horizontal displacement while held, release — and lets the door mod own
 * the state, sound and server sync. Nothing here touches the door itself.</p>
 *
 * <p>The displacement is horizontal only, because that is the axis Spooky Doors integrates. Its
 * sign carries the door's hinge (see {@link DoorSide}) so that two doors differing only in hinge
 * react the same way, while the door mod's own player-side flip is left intact — that one is what
 * makes push close the door from behind and pull open it.</p>
 *
 * <p>What a direction does depends on how it is bound, and the two can be mixed: a stick or
 * trigger integrates its travel as speed, while a face button, bumper or keyboard key — which has
 * no travel to read — steps a fixed fraction per tick while held, or a single bigger step when it
 * is bound as a one-shot. See {@link DragRate}.</p>
 */
public final class DoorDrag {

    private static final Logger LOGGER = LoggerFactory.getLogger(SpookyAction.MOD_ID);

    /** Re-trying immediately after a declined grab would spam a use every tick. */
    private static final int DECLINED_GRAB_COOLDOWN_TICKS = 10;

    /** Inputs whose deflection is a real 0..1 magnitude rather than a pressed state. */
    private static final Set<String> ANALOG_BUTTONS = Set.of(
            ButtonName.LEFT_STICK_UP, ButtonName.LEFT_STICK_DOWN,
            ButtonName.LEFT_STICK_LEFT, ButtonName.LEFT_STICK_RIGHT,
            ButtonName.RIGHT_STICK_UP, ButtonName.RIGHT_STICK_DOWN,
            ButtonName.RIGHT_STICK_LEFT, ButtonName.RIGHT_STICK_RIGHT,
            ButtonName.LEFT_TRIGGER, ButtonName.RIGHT_TRIGGER);

    private static boolean enabled;
    private static boolean dragging;
    private static int useButton = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    private static double virtualX;
    private static double virtualY;
    private static int dragSign = 1;
    private static float pushBaseline;
    private static float pullBaseline;
    private static int cooldown;

    private DoorDrag() {
    }

    /** Switched off when ControlFlex ships an API too old to read analog magnitudes. */
    public static void setEnabled(boolean value) {
        enabled = value;
        if (!value) {
            release(Minecraft.getInstance());
        }
    }

    /**
     * One client tick of the drag engine.
     *
     * <p>Called from each loader's entry point at the end of the client tick — Forge through
     * {@code TickEvent.ClientTickEvent}, Fabric through {@code ClientTickEvents.END_CLIENT_TICK}.
     * Nothing else about the tick belongs here, so this stays in the loader-agnostic half.</p>
     */
    public static void tick() {
        if (!enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            release(mc);
            cooldown = 0;
            return;
        }

        boolean held = SpookyActions.isActive(SpookyAction.GRAB);
        if (dragging) {
            if (!held) {
                release(mc);
            } else {
                step(mc);
            }
        } else if (held && cooldown == 0 && mc.gui.screen() == null) {
            grab(mc);
        }
        if (cooldown > 0) {
            cooldown--;
        }
    }

    /**
     * Presses use once and checks whether Spooky Doors swallowed it.
     *
     * <p>A declined press means the door would not accept the drag; it is released in the same
     * tick so vanilla use does not start, and the gesture is retried after a short cooldown.</p>
     */
    private static void grab(Minecraft mc) {
        BlockPos target = DoorTargeting.target(mc);
        if (target == null) {
            return;
        }
        // saveString() + getKey(String) rather than KeyMapping#getKey(): that getter is a Forge
        // patch, while the serialized name is vanilla API and parses back to the same Key.
        InputConstants.Key useKey = InputConstants.getKey(mc.options.keyUse.saveString());
        if (useKey.getType() != InputConstants.Type.MOUSE) {
            // Use is bound to a keyboard key: there is no mouse button to simulate.
            return;
        }
        useButton = useKey.getValue();

        MouseHandlerAccessor mouse = (MouseHandlerAccessor) mc.mouseHandler;
        virtualX = mc.mouseHandler.xpos();
        virtualY = mc.mouseHandler.ypos();

        long window = mc.getWindow().handle();
        mouse.cfxsd$invokeOnButton(window, new MouseButtonInfo(useButton, 0), GLFW.GLFW_PRESS);
        if (mc.options.keyUse.isDown()) {
            mouse.cfxsd$invokeOnButton(window, new MouseButtonInfo(useButton, 0), GLFW.GLFW_RELEASE);
            cooldown = DECLINED_GRAB_COOLDOWN_TICKS;
            return;
        }

        dragging = true;
        BlockState doorState = mc.level.getBlockState(target);
        // The hinge cannot change while the drag lasts, so the sign is fixed for this grab.
        dragSign = DoorSide.pushSign(doorState);
        pushBaseline = baselineOf(SpookyAction.PUSH);
        pullBaseline = baselineOf(SpookyAction.PULL);
        logGrab(doorState);
    }

    /** One line for the "push and pull are swapped" class of report: geometry plus the sign. */
    private static void logGrab(BlockState state) {
        if (!LOGGER.isDebugEnabled()) {
            return;
        }
        Object facing = state.hasProperty(DoorBlock.FACING) ? state.getValue(DoorBlock.FACING) : "?";
        Object hinge = state.hasProperty(DoorBlock.HINGE) ? state.getValue(DoorBlock.HINGE) : "?";
        LOGGER.debug("[{}] grabbed a door, baselines push={} pull={} facing={} hinge={} pushSign={}",
                SpookyAction.MOD_ID, pushBaseline, pullBaseline, facing, hinge, dragSign);
    }

    /**
     * One tick of dragging: both input models advance while their binding is held.
     *
     * <p>Each direction is resolved on its own so one analog stick and one digital button can be
     * mixed — for example a stick for pushing and a face button for pulling back.</p>
     */
    private static void step(Minecraft mc) {
        IControllerState state = controllerState();
        String pushButton = boundButton(SpookyAction.PUSH);
        String pullButton = boundButton(SpookyAction.PULL);
        boolean pushAnalog = isAnalog(pushButton);
        boolean pullAnalog = isAnalog(pullButton);

        boolean pushDown = SpookyActions.isActive(SpookyAction.PUSH);
        boolean pullDown = SpookyActions.isActive(SpookyAction.PULL);

        // Only needed for digital bindings, and only to pick the step size: a HOLD keeps the
        // action active for as long as it is held, a one-shot lasts a single tick.
        boolean pushHold = SpookyActions.isBoundAsHold(SpookyAction.PUSH);
        boolean pullHold = SpookyActions.isBoundAsHold(SpookyAction.PULL);

        double pushUnits = DragRate.oneTick(pushAnalog,
                DragRate.delta(magnitudeOf(state, pushButton), pushBaseline), pushDown, pushHold);
        double pullUnits = DragRate.oneTick(pullAnalog,
                DragRate.delta(magnitudeOf(state, pullButton), pullBaseline), pullDown, pullHold);

        double displacement = DragRate.signed(pushUnits, pullUnits);
        if (displacement == 0.0) {
            return;
        }
        // Our cursor has no physical left/right, so the hinge flip Spooky Doors would apply to a
        // real mouse is applied here instead. Its other flip (player side) is deliberately left
        // alone: that one already makes push close the door when you stand behind it.
        double step = displacement * dragSign;
        virtualX += step;
        MouseHandlerAccessor mouse = (MouseHandlerAccessor) mc.mouseHandler;
        // 26.3's onMove takes the relative delta as well; Spooky Doors ignores it (it diffs the
        // absolute position itself), but passing what we actually moved keeps it consistent.
        mouse.cfxsd$invokeOnMove(mc.getWindow().handle(), virtualX, virtualY, step, 0.0);
    }

    private static void release(Minecraft mc) {
        if (!dragging) {
            return;
        }
        dragging = false;
        dragSign = 1;
        if (mc == null) {
            return;
        }
        MouseHandlerAccessor mouse = (MouseHandlerAccessor) mc.mouseHandler;
        mouse.cfxsd$invokeOnButton(mc.getWindow().handle(),
                new MouseButtonInfo(useButton, 0), GLFW.GLFW_RELEASE);
    }

    /**
     * Only a stick direction or a trigger has travel worth subtracting. A face button or a
     * keyboard key is binary, so its baseline stays zero and holding it counts as full
     * deflection.
     */
    private static boolean isAnalog(String button) {
        return button != null && ANALOG_BUTTONS.contains(button);
    }

    private static float baselineOf(SpookyAction action) {
        String button = boundButton(action);
        return isAnalog(button) ? magnitudeOf(controllerState(), button) : 0.0f;
    }

    /** 0..1 deflection of one bound button, or zero when it cannot report travel. */
    private static float magnitudeOf(IControllerState state, String button) {
        return state == null || button == null ? 0.0f : AnalogValues.magnitude(state, button);
    }

    /** The action's own button, ignoring a shift modifier listed before it. */
    private static String boundButton(SpookyAction action) {
        IActionBindingProvider bindings = ControlFlexApi.getActionBindingProvider();
        if (bindings == null) {
            return null;
        }
        IActionBindingInfo info = bindings.getActiveBinding(action.actionId());
        if (info == null || !info.isBound()) {
            return null;
        }
        List<String> buttons = info.getButtons();
        return buttons.isEmpty() ? null : buttons.get(buttons.size() - 1);
    }

    private static IControllerState controllerState() {
        IInputProvider inputs = ControlFlexApi.getInputProvider();
        return inputs == null ? null : inputs.getControllerState();
    }
}
