package dev.lilkuzco.missileprogram.client.mesh;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.List;

/**
 * The missile's triangle mesh, baked into entity space and ready to draw.
 *
 * <p>Everything position-shaped is resolved before one of these exists: the sidecar's
 * {@code origin} has been subtracted and its {@code scale} applied, so a vertex is exactly where
 * it will be drawn relative to the entity's position. The renderer applies heading and elevation
 * and nothing else, which keeps the per-frame path free of per-vertex matrix work — the same
 * division the aircraft mod settled on for its airframes, and the reason a 6,480-triangle
 * missile can be re-emitted every frame without anybody noticing.
 *
 * <p>Colour is per part, not per vertex: the source material is a flat diffuse colour with no
 * texture. The value stored here is already 8-bit sRGB; see {@link ObjLoader} for why the MTL's
 * numbers are treated as linear on the way in.
 */
public final class MissileMesh {

    /** One OBJ object/material run: a triangle list with a single flat colour. */
    public record Part(String name, float[] positions, float[] normals, int[] indices,
                       int red, int green, int blue, int alpha, boolean translucent) {

        public int triangleCount() { return indices.length / 3; }
    }

    private final List<Part> parts;
    private final AABB bounds;
    private final boolean hasTranslucent;
    private final int triangles;

    MissileMesh(List<Part> parts, AABB bounds) {
        this.parts = List.copyOf(parts);
        this.bounds = bounds;
        this.hasTranslucent = parts.stream().anyMatch(Part::translucent);
        this.triangles = parts.stream().mapToInt(Part::triangleCount).sum();
    }

    public List<Part> parts() { return parts; }

    /** Entity-space extent of every vertex, before heading or elevation is applied. */
    public AABB bounds() { return bounds; }

    public boolean hasTranslucent() { return hasTranslucent; }

    public int triangleCount() { return triangles; }

    /**
     * Emits the mesh into {@code consumer} under {@code pose}.
     *
     * <p>Called once per frame for an opaque mesh and twice when it has translucent parts — once
     * under the solid render type, once under the translucent one — with {@code translucentPass}
     * selecting which parts each call draws. Minecraft's entity render types are quad lists, so
     * every triangle is written as a quad with its last vertex repeated; a degenerate edge is
     * free to rasterise.
     *
     * <p>Back faces are culled in software. 26.2's entity pipelines have culling off, and an
     * opaque hull that draws its interior walls shows them, lit, through any seam between parts.
     * The Minuteman winds all 6,480 of its triangles counter-clockwise outward (measured at
     * import), so culling costs nothing that was meant to be seen and halves what is submitted.
     */
    public void render(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay,
                       boolean translucentPass) {
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        for (Part part : parts) {
            if (part.translucent != translucentPass) {
                continue;
            }
            float[] p = part.positions;
            float[] n = part.normals;
            int[] idx = part.indices;
            for (int t = 0; t + 2 < idx.length; t += 3) {
                int i0 = idx[t], i1 = idx[t + 1], i2 = idx[t + 2];
                if (!facesCamera(pose, p, i0, i1, i2, a, b, c)) {
                    continue;
                }
                vertex(pose, consumer, part, p, n, i0, light, overlay);
                vertex(pose, consumer, part, p, n, i1, light, overlay);
                vertex(pose, consumer, part, p, n, i2, light, overlay);
                vertex(pose, consumer, part, p, n, i2, light, overlay);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, Part part,
                               float[] p, float[] n, int i, int light, int overlay) {
        int pi = i * 3;
        consumer.addVertex(pose, p[pi], p[pi + 1], p[pi + 2])
                .setColor(part.red, part.green, part.blue, part.alpha)
                // The bound texture is a flat white sheet; sampling its centre keeps the colour
                // entirely in the vertex and stays clear of any edge filtering.
                .setUv(0.5F, 0.5F)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, n[pi], n[pi + 1], n[pi + 2]);
    }

    /**
     * True when the triangle's counter-clockwise face points at the camera.
     *
     * <p>Done in view space, where the camera sits at the origin: the face normal is the cross
     * product of two edges, and it faces the camera when it points back toward the origin from
     * any vertex. That is exact under perspective, unlike testing the winding of the projected
     * 2-D points.
     */
    private static boolean facesCamera(PoseStack.Pose pose, float[] p, int i0, int i1, int i2,
                                       Vector3f a, Vector3f b, Vector3f c) {
        pose.pose().transformPosition(p[i0 * 3], p[i0 * 3 + 1], p[i0 * 3 + 2], a);
        pose.pose().transformPosition(p[i1 * 3], p[i1 * 3 + 1], p[i1 * 3 + 2], b);
        pose.pose().transformPosition(p[i2 * 3], p[i2 * 3 + 1], p[i2 * 3 + 2], c);
        b.sub(a);
        c.sub(a);
        b.cross(c);
        return b.dot(a) < 0.0F;
    }
}
