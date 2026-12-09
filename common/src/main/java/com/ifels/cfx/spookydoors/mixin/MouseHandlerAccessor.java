package com.ifels.cfx.spookydoors.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reaches the mouse pipeline Spooky Doors listens on.
 *
 * <p>Spooky Doors mixes into {@code MouseHandler.onButton} and {@code MouseHandler.onMove}, so the
 * only way to drive a door without touching its code is to replay the same calls a real mouse
 * would produce. Both are private to the bridge: no other mod is expected to call them.</p>
 *
 * <p>26.x folded the old {@code onPress(long,int,int,int)} into
 * {@code onButton(long, MouseButtonInfo, int)} — the button and its modifiers now travel in a
 * record, which is why the invoker takes one. 26.3 also grew {@code onMove} two parameters: the
 * relative delta it applies on top of the absolute position.</p>
 *
 * <p>{@code onMove} takes <b>absolute</b> cursor coordinates, not a delta — the callee subtracts
 * the previous position itself. The bridge therefore keeps its own virtual cursor and feeds it
 * forward, seeded from the real cursor at grab time so the first move does not produce a jump.
 * The seed used to come from the public {@code xpos()}/{@code ypos()} methods; 26.4 made the
 * fields private and exposed only scaled getters, so the raw positions are read through the two
 * accessors below.</p>
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Invoker("onButton")
    void cfxsd$invokeOnButton(long window, MouseButtonInfo button, int action);

    @Invoker("onMove")
    void cfxsd$invokeOnMove(long window, double x, double y, double dx, double dy);

    @Accessor("xpos")
    double cfxsd$xpos();

    @Accessor("ypos")
    double cfxsd$ypos();
}
