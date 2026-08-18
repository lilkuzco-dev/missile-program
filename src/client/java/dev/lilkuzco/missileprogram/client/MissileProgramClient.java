package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.MissileProgramMenus;
import net.fabricmc.api.ClientModInitializer;
import dev.lilkuzco.missileprogram.MissileProgramEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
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

        // Registered before anything can spawn one. An entity type with no renderer is not an
        // invisible entity, it is a null dereference on the render thread.
        ModelLayerRegistry.registerModelLayer(MissileModel.LAYER, MissileModel::createLayer);
        EntityRendererRegistry.register(MissileProgramEntities.MISSILE, MissileRenderer::new);
    }
}
