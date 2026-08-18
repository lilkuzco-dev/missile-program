package dev.lilkuzco.missileprogram.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lilkuzco.missileprogram.MissileProgram;
import dev.lilkuzco.missileprogram.missile.MissileEntity;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/**
 * Draws the missile, pointed where it is going.
 *
 * <p>Registered unconditionally, because the alternative is not "no model" — it is a hard client
 * crash. {@code EntityRenderDispatcher} returns null for an unregistered entity type and the
 * render thread dereferences it; cosmos 0.1.0-A shipped exactly that and the server log was clean
 * the whole time.
 */
public class MissileRenderer extends EntityRenderer<MissileEntity, MissileRenderer.State> {

    private static final Identifier TEXTURE = MissileProgram.id("textures/entity/missile.png");

    private final Model.Simple model;

    public MissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MissileModel.LAYER);
        this.model = new Model.Simple(root, RenderTypes::entitySolid);
        this.shadowRadius = 0.0F;
    }

    /** Everything the draw needs, copied while the entity is still legal to read. */
    public static class State extends EntityRenderState {
        public float heading;
        public float elevation;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MissileEntity missile, State state, float partialTick) {
        super.extractRenderState(missile, state, partialTick);
        state.heading = missile.heading();
        state.elevation = missile.elevation();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        RenderType renderType = RenderTypes.entitySolid(TEXTURE);

        poseStack.pushPose();
        // Swing the heading round, then tip the nose over from straight up to the flight angle.
        // The mesh points along +y, so an elevation of 90 needs no tip at all and one of 0 needs
        // a full quarter turn.
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-state.heading));
        poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F - state.elevation));
        collector.submitModel(model, Unit.INSTANCE, poseStack, renderType, state.lightCoords,
                OverlayTexture.NO_OVERLAY, -1, null);
        poseStack.popPose();
    }
}
