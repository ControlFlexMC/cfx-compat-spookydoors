package com.ifels.cfx.spookydoors.neoforge;

import com.ifels.cfx.spookydoors.DoorDrag;
import com.ifels.cfx.spookydoors.SpookyAction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NeoForge entry point (MC 1.21.1).
 *
 * <p>It does nothing but wire the client tick: everything else happens through the ControlFlex
 * SPI plugin ({@code SpookyDoorsPlugin}) once ControlFlex is ready, so no door logic runs while
 * the controller stack is still loading.</p>
 *
 * <p>{@code dist = Dist.CLIENT} keeps the class out of a dedicated server, which matters because
 * {@link DoorDrag} references client-only types.</p>
 */
@Mod(value = SpookyAction.MOD_ID, dist = Dist.CLIENT)
public final class SpookyDoorsNeoForge {

    private static final Logger LOGGER = LoggerFactory.getLogger(SpookyAction.MOD_ID);

    public SpookyDoorsNeoForge() {
        // 21.1 split the old phased ClientTickEvent; the tick runs at END natively, which is what
        // DoorDrag expects (ControlFlex's own dispatch has already happened by then).
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> DoorDrag.tick());
        LOGGER.info("[{}] NeoForge entry ready — door drag arms when ControlFlex is ready",
                SpookyAction.MOD_ID);
    }
}
