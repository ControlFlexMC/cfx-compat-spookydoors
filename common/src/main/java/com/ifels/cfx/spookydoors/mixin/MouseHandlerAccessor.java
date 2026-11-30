package com.ifels.cfx.spookydoors.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reaches the mouse pipeline Spooky Doors listens on.
 *
 * <p>Spooky Doors mixes into {@code MouseHandler.onPress} and {@code MouseHandler.onMove}, so the
 * only way to drive a door without touching its code is to replay the same calls a real mouse
 * would produce. Both are private to the bridge: no other mod is expected to call them.</p>
 *
 * <p>{@code onMove} takes <b>absolute</b> cursor coordinates, not a delta — the callee subtracts
 * the previous position itself. The bridge therefore keeps its own virtual cursor and feeds it
 * forward, seeded from the real cursor at grab time so the first move does not produce a jump.
 * On 1.21 those coordinates come from the public {@code xpos()}/{@code ypos()} methods, so only
 * the two invokers need a mixin here.</p>
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Invoker("onPress")
    void cfxsd$invokeOnPress(long window, int button, int action, int modifiers);

    @Invoker("onMove")
    void cfxsd$invokeOnMove(long window, double x, double y);
}
