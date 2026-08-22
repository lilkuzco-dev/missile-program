package dev.lilkuzco.missileprogram.client.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lilkuzco.missileprogram.MissileProgram;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Loads the missile's mesh from its sidecar.
 *
 * <p>The missile gets its real model from two files under {@code assets/missile_program/models/entity/}:
 * the artist's {@code .obj} (with its {@code .mtl} beside it, shipped as received), and
 * {@code missile.json}, a sidecar that says how to stand it in the world:
 *
 * <pre>{
 *   "mesh":   "missile_program:models/entity/lgm-30g-minuteman-iii.obj",
 *   "origin": [0.0, 0.0, 0.0],
 *   "scale":  1.0
 * }</pre>
 *
 * <p>{@code origin} is the point in the file's own coordinates placed at the entity's position.
 * That position is the kinetics body, and it is also where {@code LaunchTracker} emits the
 * exhaust, so the origin belongs at the base of the missile: the flame then comes out of the
 * nozzle, and the model stands on the pad it launches from. The mesh must point its nose along
 * +y, which is the convention the renderer's heading/elevation tilt assumes. {@code scale} is
 * units-to-blocks; the Minuteman is built in metres and flown at 1.0, the same real-scale
 * convention the aircraft mod's airframes use.
 *
 * <p>Loaded once per renderer construction. Entity renderers are rebuilt on every resource
 * reload, so an F3+T picks up a changed file. A failure is logged once and answered with the cube
 * model rather than a crash, and is also recorded in {@link #status()} so that the render battery
 * can refuse to pass on a fallback — a missile drawn as the old cubes is not a missile drawn
 * wrong, but it is not the one that was asked for either, and a screenshot of it looks fine.
 */
public final class MissileMeshes {

    public static final Identifier SIDECAR = MissileProgram.id("models/entity/missile.json");

    /** What the last load attempt produced. Read by the render battery. */
    public record Status(boolean loaded, String detail) {}

    private static volatile Status status = new Status(false, "not attempted");

    private MissileMeshes() {}

    public static Status status() {
        return status;
    }

    /** The missile mesh, or empty if the sidecar is absent or any file in the chain is bad. */
    public static Optional<MissileMesh> load(ResourceManager resources) {
        Optional<Resource> resource = resources.getResource(SIDECAR);
        if (resource.isEmpty()) {
            status = new Status(false, "no sidecar at " + SIDECAR);
            MissileProgram.LOG.warn("Missile mesh sidecar {} is missing; drawing the cube model",
                    SIDECAR);
            return Optional.empty();
        }
        try {
            JsonObject json;
            try (Reader reader = resource.get().openAsReader()) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            if (!json.has("mesh")) {
                throw new IOException("sidecar has no \"mesh\" entry");
            }
            Identifier meshId = Identifier.parse(json.get("mesh").getAsString());
            Vector3f origin = new Vector3f();
            if (json.has("origin")) {
                JsonArray o = json.getAsJsonArray("origin");
                if (o.size() != 3) {
                    throw new IOException("\"origin\" must have three numbers");
                }
                origin.set(o.get(0).getAsFloat(), o.get(1).getAsFloat(), o.get(2).getAsFloat());
            }
            float scale = json.has("scale") ? json.get("scale").getAsFloat() : 1.0F;
            if (!(scale > 0.0F)) {
                throw new IOException("\"scale\" must be positive");
            }

            String obj = readText(resources, meshId);
            // An mtllib is named relative to the OBJ, so it resolves in the OBJ's own directory.
            String dir = meshId.getPath().contains("/")
                    ? meshId.getPath().substring(0, meshId.getPath().lastIndexOf('/') + 1) : "";
            ObjLoader.MaterialSource materials = name -> {
                if (!Identifier.isValidPath(dir + name)) {
                    throw new IOException("mtllib '" + name + "' is not a valid resource path");
                }
                return readText(resources, Identifier.fromNamespaceAndPath(meshId.getNamespace(),
                        dir + name));
            };

            MissileMesh mesh = ObjLoader.load(obj, materials, origin, scale);
            String detail = String.format("%s: %d parts, %d triangles, bounds %s", meshId,
                    mesh.parts().size(), mesh.triangleCount(), mesh.bounds());
            status = new Status(true, detail);
            MissileProgram.LOG.info("Loaded missile mesh {}", detail);
            return Optional.of(mesh);
        } catch (IOException | RuntimeException e) {
            // Once per reload, then the cube model: a broken file costs one warning, not one per
            // frame. The battery reads status() and fails the run, so it cannot ship this way.
            status = new Status(false, e.toString());
            MissileProgram.LOG.warn("Missile mesh ({}) failed to load; drawing the cube model: {}",
                    SIDECAR, e.toString());
            return Optional.empty();
        }
    }

    private static String readText(ResourceManager resources, Identifier id) throws IOException {
        try (InputStream in = resources.getResourceOrThrow(id).open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
