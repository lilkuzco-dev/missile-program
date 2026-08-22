package dev.lilkuzco.missileprogram.client.mesh;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads a Wavefront {@code .obj} file and its {@code .mtl} into a {@link MissileMesh}.
 *
 * <p>An OBJ keeps its colours in a separate material file that is easy to lose — the Minuteman
 * arrived with its {@code .mtl} in a different folder from its geometry — so the material file is
 * <b>required</b>, not optional: a {@code mtllib} that cannot be read, or a {@code usemtl} naming
 * a material no library defines, is an error that names the file rather than a missile drawn in
 * flat white with nothing said. A loader that tolerates what it does not understand produces a
 * model that is subtly off with no error, and this repository has already paid for a texture
 * writer that silently truncated what it did not expect.
 *
 * <p><b>Scope, stated so it is not discovered later.</b> This reads what a modelling tool exports
 * for a solid-colour model: {@code v}, {@code vn}, {@code f} in every index form ({@code v},
 * {@code v/vt}, {@code v//vn}, {@code v/vt/vn}, negative indices included), polygons of any size
 * (fan-triangulated), {@code o}/{@code g} for part names, {@code usemtl}/{@code mtllib}, and from
 * the MTL the diffuse colour {@code Kd} and dissolve {@code d}/{@code Tr}. Texture coordinates,
 * smoothing groups, lines and points are ignored because nothing here can draw them; any other
 * statement — curves, surfaces, texture maps — is rejected by name.
 *
 * <p><b>Colour space.</b> {@code Kd} is treated as linear and converted to sRGB on the way in. The
 * MTL format does not say which it is, but the exporter that wrote this file ("three-d-stage")
 * also wrote the aircraft mod's GLBs, whose base colours are linear by specification and came
 * out nearly black until converted. The same numbers read the same way: its "stencil_white" is
 * 0.687, which is a mid grey as sRGB and the white it is named for as linear.
 */
public final class ObjLoader {

    /** Resolves a {@code mtllib} name to the library's text, or throws if it cannot be read. */
    @FunctionalInterface
    public interface MaterialSource {
        String read(String name) throws IOException;
    }

    private record Material(int red, int green, int blue, int alpha, boolean translucent) {}

    private static final Material UNNAMED = new Material(255, 255, 255, 255, false);

    /** Statements that carry nothing this loader draws, and are therefore skipped in silence. */
    private static final Set<String> IGNORED = Set.of("vt", "vp", "s", "l", "p", "mg");

    private final MaterialSource materialSource;
    private final Vector3f origin;
    private final float scale;

    private final List<float[]> positions = new ArrayList<>();
    private final List<float[]> normals = new ArrayList<>();
    private final Map<String, Material> materials = new HashMap<>();
    private final List<MissileMesh.Part> parts = new ArrayList<>();
    private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
    private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);

    // The run being accumulated: consecutive faces under one object and one material.
    private String object = "default";
    private String material = null;
    private final Map<Long, Integer> runVertices = new HashMap<>();
    private final List<Float> runPositions = new ArrayList<>();
    private final List<Float> runNormals = new ArrayList<>();
    private final List<Integer> runIndices = new ArrayList<>();

    private ObjLoader(MaterialSource materialSource, Vector3f origin, float scale) {
        this.materialSource = materialSource;
        this.origin = origin;
        this.scale = scale;
    }

    /**
     * Parses {@code objText} and bakes it into entity space.
     *
     * @param materials how to read each {@code mtllib} the file names
     * @param origin    the point in the file's own coordinates that is placed at the entity's
     *                  position
     * @param scale     units-to-blocks; 1 for a model built in metres
     */
    public static MissileMesh load(String objText, MaterialSource materials, Vector3f origin,
                                   float scale) throws IOException {
        ObjLoader loader = new ObjLoader(materials, origin, scale);
        loader.parse(objText);
        return loader.finish();
    }

    // -------------------------------------------------------------------- OBJ

    private void parse(String text) throws IOException {
        String[] lines = text.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            int lineNo = i + 1;
            String line = lines[i].strip();
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case "v" -> positions.add(triple(t, lineNo));
                case "vn" -> normals.add(triple(t, lineNo));
                case "f" -> face(t, lineNo);
                case "o", "g" -> {
                    flush();
                    object = t.length > 1 ? line.substring(t[0].length()).strip() : "default";
                }
                case "usemtl" -> {
                    flush();
                    if (t.length < 2) {
                        throw new IOException("line " + lineNo + ": usemtl with no name");
                    }
                    material = t[1];
                }
                case "mtllib" -> {
                    if (t.length < 2) {
                        throw new IOException("line " + lineNo + ": mtllib with no name");
                    }
                    // Names may contain spaces; everything after the keyword is one library.
                    String name = line.substring(t[0].length()).strip();
                    parseMaterials(name, materialSource.read(name));
                }
                default -> {
                    if (!IGNORED.contains(t[0])) {
                        throw new IOException("line " + lineNo + ": unsupported OBJ statement '"
                                + t[0] + "'");
                    }
                }
            }
        }
        flush();
    }

    private static float[] triple(String[] t, int lineNo) throws IOException {
        if (t.length < 4) {
            throw new IOException("line " + lineNo + ": '" + t[0] + "' needs three numbers");
        }
        try {
            return new float[] {Float.parseFloat(t[1]), Float.parseFloat(t[2]), Float.parseFloat(t[3])};
        } catch (NumberFormatException e) {
            throw new IOException("line " + lineNo + ": bad number in '" + t[0] + "'", e);
        }
    }

    private void face(String[] t, int lineNo) throws IOException {
        int n = t.length - 1;
        if (n < 3) {
            throw new IOException("line " + lineNo + ": face with " + n + " vertices");
        }
        int[] vi = new int[n];
        int[] ni = new int[n];
        boolean hasNormals = true;
        for (int k = 0; k < n; k++) {
            String[] ref = t[k + 1].split("/", -1);
            vi[k] = resolve(ref[0], positions.size(), lineNo, "vertex");
            if (ref.length >= 3 && !ref[2].isEmpty()) {
                ni[k] = resolve(ref[2], normals.size(), lineNo, "normal");
            } else {
                hasNormals = false;
            }
        }
        // Fan triangulation: correct for the convex polygons a cylinder-and-box model is made of.
        for (int k = 1; k + 1 < n; k++) {
            if (hasNormals) {
                emit(vi[0], ni[0]);
                emit(vi[k], ni[k]);
                emit(vi[k + 1], ni[k + 1]);
            } else {
                // No normals: the triangle shades as a facet, with its own geometric normal.
                float[] fn = faceNormal(positions.get(vi[0]), positions.get(vi[k]),
                        positions.get(vi[k + 1]));
                emitFlat(vi[0], fn);
                emitFlat(vi[k], fn);
                emitFlat(vi[k + 1], fn);
            }
        }
    }

    /** OBJ indices are 1-based; negative ones count back from the most recent definition. */
    private static int resolve(String s, int count, int lineNo, String what) throws IOException {
        int i;
        try {
            i = Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IOException("line " + lineNo + ": bad " + what + " index '" + s + "'", e);
        }
        int zeroBased = i > 0 ? i - 1 : i < 0 ? count + i : -1;
        if (zeroBased < 0 || zeroBased >= count) {
            throw new IOException("line " + lineNo + ": " + what + " index " + i + " of " + count);
        }
        return zeroBased;
    }

    private void emit(int vi, int ni) {
        long key = ((long) vi << 32) | (ni & 0xFFFFFFFFL);
        Integer index = runVertices.get(key);
        if (index == null) {
            index = runPositions.size() / 3;
            runVertices.put(key, index);
            float[] p = positions.get(vi);
            float[] nrm = normals.get(ni);
            push(runPositions, p);
            push(runNormals, nrm);
        }
        runIndices.add(index);
    }

    private void emitFlat(int vi, float[] fn) {
        int index = runPositions.size() / 3;
        push(runPositions, positions.get(vi));
        push(runNormals, fn);
        runIndices.add(index);
    }

    private static void push(List<Float> list, float[] v) {
        list.add(v[0]);
        list.add(v[1]);
        list.add(v[2]);
    }

    private static float[] faceNormal(float[] a, float[] b, float[] c) {
        Vector3f e1 = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        Vector3f e2 = new Vector3f(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
        Vector3f n = e1.cross(e2);
        if (n.lengthSquared() > 1.0e-12F) {
            n.normalize();
        } else {
            n.set(0.0F, 1.0F, 0.0F);
        }
        return new float[] {n.x, n.y, n.z};
    }

    /** Closes the current run as a part, baked into entity space. */
    private void flush() throws IOException {
        if (runIndices.isEmpty()) {
            runVertices.clear();
            return;
        }
        Material m;
        if (material == null) {
            m = UNNAMED;
        } else {
            m = materials.get(material);
            if (m == null) {
                throw new IOException("material '" + material + "' used by '" + object
                        + "' is not defined in any mtllib the file names");
            }
        }

        float[] p = new float[runPositions.size()];
        float[] n = new float[runNormals.size()];
        Vector3f v = new Vector3f();
        for (int i = 0; i < p.length; i += 3) {
            v.set(runPositions.get(i), runPositions.get(i + 1), runPositions.get(i + 2));
            v.sub(origin).mul(scale);
            p[i] = v.x;
            p[i + 1] = v.y;
            p[i + 2] = v.z;
            min.min(v);
            max.max(v);

            // Uniform scale and no rotation: a normal needs renormalising and nothing else.
            v.set(runNormals.get(i), runNormals.get(i + 1), runNormals.get(i + 2));
            if (v.lengthSquared() > 1.0e-12F) {
                v.normalize();
            } else {
                v.set(0.0F, 1.0F, 0.0F);
            }
            n[i] = v.x;
            n[i + 1] = v.y;
            n[i + 2] = v.z;
        }
        int[] idx = new int[runIndices.size()];
        for (int i = 0; i < idx.length; i++) {
            idx[i] = runIndices.get(i);
        }
        parts.add(new MissileMesh.Part(object, p, n, idx, m.red, m.green, m.blue, m.alpha,
                m.translucent));

        runVertices.clear();
        runPositions.clear();
        runNormals.clear();
        runIndices.clear();
    }

    // -------------------------------------------------------------------- MTL

    private void parseMaterials(String libraryName, String text) throws IOException {
        String name = null;
        float r = 1.0F, g = 1.0F, b = 1.0F, alpha = 1.0F;
        String[] lines = text.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case "newmtl" -> {
                    if (name != null) {
                        materials.put(name, material(r, g, b, alpha));
                    }
                    if (t.length < 2) {
                        throw new IOException(libraryName + " line " + (i + 1) + ": newmtl with no name");
                    }
                    name = t[1];
                    r = g = b = alpha = 1.0F;
                }
                case "Kd" -> {
                    float[] kd = triple(t, i + 1);
                    r = kd[0];
                    g = kd[1];
                    b = kd[2];
                }
                case "d" -> alpha = single(t, libraryName, i + 1);
                case "Tr" -> alpha = 1.0F - single(t, libraryName, i + 1);
                case "Ka", "Ks", "Ke", "Ns", "Ni", "illum", "Tf", "sharpness" -> {
                    // Lighting parameters Minecraft's entity shader has no use for.
                }
                default -> {
                    if (t[0].startsWith("map_") || t[0].equals("bump") || t[0].equals("disp")
                            || t[0].equals("decal") || t[0].equals("refl")) {
                        throw new IOException(libraryName + ": material '" + name + "' uses '"
                                + t[0] + "'; this loader draws flat colours only");
                    }
                    throw new IOException(libraryName + " line " + (i + 1)
                            + ": unsupported MTL statement '" + t[0] + "'");
                }
            }
        }
        if (name != null) {
            materials.put(name, material(r, g, b, alpha));
        }
        if (materials.isEmpty()) {
            throw new IOException(libraryName + " defines no materials");
        }
    }

    private static float single(String[] t, String library, int lineNo) throws IOException {
        if (t.length < 2) {
            throw new IOException(library + " line " + lineNo + ": '" + t[0] + "' needs a number");
        }
        try {
            return Float.parseFloat(t[1]);
        } catch (NumberFormatException e) {
            throw new IOException(library + " line " + lineNo + ": bad number in '" + t[0] + "'", e);
        }
    }

    private static Material material(float r, float g, float b, float alpha) {
        boolean translucent = alpha < 1.0F;
        return new Material(toSrgb8(r), toSrgb8(g), toSrgb8(b),
                translucent ? Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) : 255, translucent);
    }

    /** Linear to 8-bit sRGB; see the class comment for why {@code Kd} is read as linear. */
    static int toSrgb8(float linear) {
        float c = Mth.clamp(linear, 0.0F, 1.0F);
        float s = c <= 0.0031308F ? c * 12.92F : (float) (1.055 * Math.pow(c, 1.0 / 2.4) - 0.055);
        return Math.round(Mth.clamp(s, 0.0F, 1.0F) * 255.0F);
    }

    // ----------------------------------------------------------------- finish

    private MissileMesh finish() throws IOException {
        if (parts.isEmpty()) {
            throw new IOException("OBJ contains no faces");
        }
        AABB bounds = new AABB(min.x, min.y, min.z, max.x, max.y, max.z);
        return new MissileMesh(parts, bounds);
    }
}
