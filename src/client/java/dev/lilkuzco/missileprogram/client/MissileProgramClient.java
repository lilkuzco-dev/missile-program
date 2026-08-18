package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.MissileProgramMenus;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

/**
 * Client entrypoint: renderers, models, screens and the particle trail.
 *
 * <p>Everything registered here is a <em>view</em>. The missile's authoritative state lives in the
 * kinetics service on the server tick (CLAUDE.md rule 7); if a client never renders a frame of a
 * flight, the only thing lost is the spectacle.
 */
public final class MissileProgramClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        MenuScreens.register(MissileProgramMenus.CENTRIFUGE, CentrifugeScreen::new);
        MenuScreens.register(MissileProgramMenus.LAUNCHER, LauncherScreen::new);
    }
}
