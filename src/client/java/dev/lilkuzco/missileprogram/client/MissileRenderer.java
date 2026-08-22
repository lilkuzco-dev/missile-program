package dev.lilkuzco.missileprogram.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.lilkuzco.missileprogram.MissileProgram;
import dev.lilkuzco.missileprogram.client.mesh.MissileMesh;
import dev.lilkuzco.missileprogram.client.mesh.MissileMeshes;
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
import net.minecraft.world.phys.AABB;

/**
 * Draws the missile, pointed where it is going.
 *
 * <p>Registered unconditionally, because the alternative is not "no model" — it is a hard client
 * crash. {@code EntityRenderDispatcher} returns null for an unregistered entity type and the
 * render thread dereferences it; cosmos 0.1.0-A shipped exactly that and the server log was clean
 * the whole time.
 *
 * <p>The missile is the LGM-30G Minuteman III mesh under {@code models/entity/}, loaded by
 * {@link MissileMeshes} and drawn at the scale it was built in through
 * {@link SubmitNodeCollector#submitCustomGeometry}. The cube model in {@link MissileModel} is
 * the fallback when that file cannot be loaded — never the intended picture, and the render
 * battery fails the run if it is what gets drawn.
 */
public class MissileRenderer extends EntityRenderer<MissileEntity, MissileRenderer.State> {

    private static final Identifier TEXTURE = MissileProgram.id("textures/entity/missile.png");

    /**
     * A flat white sheet, so the mesh's colour is entirely its vertex colour. The entity render
     * types all sample a texture; binding none is not an option, and binding the cube model's
     * sheet would tint the Minuteman with whatever pixel its UVs happened to land on.
     */
    private static final Identifier WHITE = MissileProgram.id("textures/entity/white.png");

    private final Model.Simple model;
    private final MissileMesh mesh;

    public MissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(MissileModel.LAYER);
        this.model = new Model.Simple(root, RenderTypes::entitySolid);
        this.mesh = MissileMeshes.load(context.getResourceManager()).orElse(null);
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

    /**
     * The box frustum culling tests, which has to contain what is drawn rather than what is
     * collided with.
     *
     * <p>The entity is 0.6 blocks square; the Minuteman is 18 blocks long. Cull against the small
     * box and the missile blinks out whenever its base leaves the frame with the rest of it still
     * in view. So the mesh's own extent is used, taken as a radius so it is right at every
     * heading and elevation without recomputing. The cube model keeps the entity box, which was
     * sized to contain it.
     */
    @Override
    protected AABB getBoundingBoxForCulling(MissileEntity missile) {
        AABB box = super.getBoundingBoxForCulling(missile);
        if (mesh == null) {
            return box;
        }
        AABB b = mesh.bounds();
        double reach = Math.max(Math.max(Math.abs(b.minX), Math.abs(b.maxX)),
                Math.max(Math.max(Math.abs(b.minZ), Math.abs(b.maxZ)),
                        Math.max(Math.abs(b.minY), Math.abs(b.maxY))));
        double x = missile.getX(), y = missile.getY(), z = missile.getZ();
        return box.minmax(new AABB(x - reach, y - reach, z - reach, x + reach, y + reach, z + reach));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        poseStack.pushPose();
        // Swing the heading round, then tip the nose over from straight up to the flight angle.
        // Both the mesh and the cube model point along +y, so an elevation of 90 needs no tip at
        // all and one of 0 needs a full quarter turn.
        //
        // POSITIVE heading. The entity computes it as atan2(vx, vz), the vanilla projectile
        // convention, under which +90 is east and a +y-about rotation of +90 carries the tipped
        // nose from +z to +x. Until 0.1.1 this was -heading, which is right for a vanilla LOOK
        // yaw and exactly mirrored for this one: heading 0 and 180 were unaffected, everything
        // else flew tail-first, and the model board only ever tested heading 0. The Minuteman
        // flew its first full battery backwards with every check green; the cube was too small
        // for anyone to tell.
        poseStack.mulPose(Axis.YP.rotationDegrees(state.heading));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F - state.elevation));

        if (mesh != null) {
            submitMesh(mesh, state, poseStack, collector);
        } else {
            RenderType renderType = RenderTypes.entitySolid(TEXTURE);
            collector.submitModel(model, Unit.INSTANCE, poseStack, renderType, state.lightCoords,
                    OverlayTexture.NO_OVERLAY, -1, null);
        }
        poseStack.popPose();
    }

    /**
     * The real model, already baked into entity space by the loader: no scale, no offset, just
     * the heading and elevation applied above. The collector snapshots the pose when the geometry
     * is submitted, so the lambdas run later against the transform that was current here.
     *
     * <p>Custom geometry does not pass through the outline path, so a spectated or Glowing missile
     * gets no halo. That is a cosmetic, lost knowingly.
     */
    private static void submitMesh(MissileMesh mesh, State state, PoseStack poseStack,
                                   SubmitNodeCollector collector) {
        int light = state.lightCoords;
        int overlay = OverlayTexture.NO_OVERLAY;
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WHITE),
                (pose, consumer) -> mesh.render(pose, consumer, light, overlay, false));
        if (mesh.hasTranslucent()) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(WHITE),
                    (pose, consumer) -> mesh.render(pose, consumer, light, overlay, true));
        }
    }
}
