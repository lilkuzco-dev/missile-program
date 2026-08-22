package dev.lilkuzco.missileprogram.client;

import dev.lilkuzco.missileprogram.MissileProgram;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The fallback missile: nose cone, body, four fins.
 *
 * <p>Since 0.1.1 the missile drawn is the LGM-30G Minuteman III mesh loaded by
 * {@code MissileMeshes}; this cube model is what the renderer falls back to if that file cannot
 * be loaded, and the render battery fails the run when it is the one photographed.
 *
 * <p><b>Positive y is up and the nose points along +y.</b> {@code submitModel} applies the 1/16
 * model-space scale itself and does not apply the vertical flip an entity renderer traditionally
 * did by hand — cosmos paid for that lesson twice, once with a model that rendered underground and
 * once with one that rendered as an eight-pixel smudge. Neither correction is applied here.
 *
 * <p>The renderer tilts the whole model to point along the flight vector, so the mesh only has to
 * know which way is forward.
 */
public final class MissileModel {

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(MissileProgram.id("missile"), "main");

    public static final String BODY = "body";
    public static final String NOSE = "nose";

    private MissileModel() {}

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // 4x4 in cross-section over 20 tall: slim, but not so slim it disappears against the sky.
        PartDefinition body = root.addOrReplaceChild(BODY,
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.0F, 0.0F, -2.0F, 4, 20, 4),
                PartPose.ZERO);

        // Nose: a shoulder and a tip, which is as close to a cone as cubes reach.
        body.addOrReplaceChild(NOSE,
                CubeListBuilder.create()
                        .texOffs(16, 0).addBox(-1.5F, 20.0F, -1.5F, 3, 4, 3)
                        .texOffs(28, 0).addBox(-1.0F, 24.0F, -1.0F, 2, 2, 2),
                PartPose.ZERO);

        // Four fins at the base. In silhouette these are what make it a missile rather than a rod.
        for (int i = 0; i < 4; i++) {
            float angle = (float) (i * Math.PI / 2.0);
            body.addOrReplaceChild("fin" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 26).addBox(-0.5F, 0.0F, 2.0F, 1, 6, 4),
                    PartPose.rotation(0.0F, angle, 0.0F));
        }

        // 64x64 sheet: the entity's own texture, not a sprite on the block atlas.
        return LayerDefinition.create(mesh, 64, 64);
    }
}
