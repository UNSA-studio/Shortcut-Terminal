package unsa.st.com.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.FloatBuffer;
import java.util.*;

/**
 * Minimal GLB (binary glTF 2.0) reader for the assembly bench block model.
 *
 * <p>Only what we need: node hierarchy with TRS / matrix transforms, mesh
 * primitives with POSITION / NORMAL / TEXCOORD_0, indices, and material →
 * base color texture index. No skins, no morph targets, no KHR extensions —
 * verified absent from our asset.</p>
 *
 * <p>Uses Gson (bundled with Minecraft) so no extra dependency.</p>
 */
public final class GlbModel {
    /** Floats per vertex: px,py,pz, nx,ny,nz, u,v  → 8 floats. */
    public static final int STRIDE = 8;

    public static final class MeshPart {
        public final float[] vertices;   // world-space (node transform applied), STRIDE floats each
        public final int[] indices;      // triangle list
        public final int materialIndex;  // index into GlbModel#materials
        public final String name;
        public MeshPart(String name, float[] vertices, int[] indices, int materialIndex) {
            this.name = name; this.vertices = vertices; this.indices = indices; this.materialIndex = materialIndex;
        }
    }

    public static final class Material {
        public final String name;
        /** index into images[], or -1 when no base color texture. */
        public final int imageIndex;
        public final float[] baseColorFactor; // rgba, 1,1,1,1 default
        public Material(String name, int imageIndex, float[] baseColorFactor) {
            this.name = name; this.imageIndex = imageIndex; this.baseColorFactor = baseColorFactor;
        }
    }

    public final List<MeshPart> parts = new ArrayList<>();
    public final List<Material> materials = new ArrayList<>();
    /** PNG bytes of each image in glTF order (may be null). */
    public final List<byte[]> images = new ArrayList<>();

    public float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
    public float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

    // ---------------------------------------------------------------- parse

    public static GlbModel parse(byte[] glb) {
        GlbModel out = new GlbModel();
        ByteBuffer bb = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        if (bb.getInt(0) != 0x46546C67 || bb.getInt(4) != 2) throw new IllegalArgumentException("not a GLB v2");
        int total = bb.getInt(8);
        int pos = 12;
        JsonObject root = null;
        int binOffset = -1, binLength = 0;
        while (pos + 8 <= total) {
            int clen = bb.getInt(pos);
            int ctype = bb.getInt(pos + 4);
            int cdata = pos + 8;
            if (ctype == 0x4E4F534A) { // 'JSON'  (exact 4-byte chunk type)
                String s = new String(glb, cdata, clen, java.nio.charset.StandardCharsets.UTF_8);
                root = JsonParser.parseString(s).getAsJsonObject();
            } else if (ctype == 0x004E4942) { // 'BIN\0'
                binOffset = cdata; binLength = clen;
            }
            pos = cdata + clen;
        }
        if (root == null || binOffset < 0) throw new IllegalArgumentException("GLB missing JSON/BIN chunk");

        // ------- raw buffers (applied onto glb array offsets)
        final int base = binOffset;

        // ------- accessors helper
        BufferReader r = new BufferReader(root, glb, base);

        // ------- images
        JsonArray imgArr = optArr(root, "images");
        for (int i = 0; i < imgArr.size(); i++) {
            JsonObject im = imgArr.get(i).getAsJsonObject();
            if (im.has("bufferView") && im.has("mimeType")) {
                int bv = im.get("bufferView").getAsInt();
                JsonObject view = root.getAsJsonArray("bufferViews").get(bv).getAsJsonObject();
                int off = base + view.get("byteOffset").getAsInt();
                int len = view.get("byteLength").getAsInt();
                out.images.add(java.util.Arrays.copyOfRange(glb, off, off + len));
            } else {
                out.images.add(null);
            }
        }

        // ------- materials (baseColorTexture index → textures → image)
        JsonArray mats = optArr(root, "materials");
        JsonArray textures = optArr(root, "textures");
        for (int i = 0; i < mats.size(); i++) {
            JsonObject m = mats.get(i).getAsJsonObject();
            String name = m.has("name") ? m.get("name").getAsString() : ("mat" + i);
            int imgIdx = -1;
            float[] col = new float[]{1, 1, 1, 1};
            if (m.has("pbrMetallicRoughness")) {
                JsonObject pbr = m.getAsJsonObject("pbrMetallicRoughness");
                if (pbr.has("baseColorTexture")) {
                    int tex = pbr.getAsJsonObject("baseColorTexture").get("index").getAsInt();
                    if (tex >= 0 && tex < textures.size()) {
                        JsonObject t = textures.get(tex).getAsJsonObject();
                        if (t.has("source")) imgIdx = t.get("source").getAsInt();
                    }
                }
                if (pbr.has("baseColorFactor")) {
                    JsonArray f = pbr.getAsJsonArray("baseColorFactor");
                    for (int k = 0; k < 4 && k < f.size(); k++) col[k] = f.get(k).getAsFloat();
                }
            }
            out.materials.add(new Material(name, imgIdx, col));
        }

        // ------- scene graph traversal
        JsonArray nodes = optArr(root, "nodes");
        JsonArray scenes = optArr(root, "scenes");
        int sceneIdx = root.has("scene") ? root.get("scene").getAsInt() : 0;
        List<Integer> roots = new ArrayList<>();
        if (scenes.size() > sceneIdx) {
            for (JsonElement e : scenes.get(sceneIdx).getAsJsonObject()
                    .getAsJsonArray("nodes")) roots.add(e.getAsInt());
        } else {
            for (int i = 0; i < nodes.size(); i++) { if (!hasParent(nodes, i)) roots.add(i); }
        }

        JsonArray meshes = optArr(root, "meshes");
        for (int rootIdx : roots) {
            walk(node(nodes, rootIdx), nodes, meshes, r, out, identity());
        }
        return out;
    }

    private static boolean hasParent(JsonArray nodes, int idx) {
        for (int i = 0; i < nodes.size(); i++) {
            JsonObject n = nodes.get(i).getAsJsonObject();
            if (n.has("children")) for (JsonElement c : n.getAsJsonArray("children"))
                if (c.getAsInt() == idx) return true;
        }
        return false;
    }

    private static JsonObject node(JsonArray nodes, int idx) {
        return nodes.get(idx).getAsJsonObject();
    }

    // 4x4 matrices, column-major float[16] (matches glTF and JOML).
    private static float[] identity() {
        return new float[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
    }

    /** Extract local TRS or matrix of node as column-major 4x4. */
    private static float[] localMatrix(JsonObject n) {
        if (n.has("matrix")) {
            JsonArray a = n.getAsJsonArray("matrix");
            float[] m = new float[16];
            for (int i = 0; i < 16; i++) m[i] = a.get(i).getAsFloat();
            return m;
        }
        float tx = 0, ty = 0, tz = 0;
        if (n.has("translation")) {
            JsonArray a = n.getAsJsonArray("translation");
            tx = a.get(0).getAsFloat(); ty = a.get(1).getAsFloat(); tz = a.get(2).getAsFloat();
        }
        float qx = 0, qy = 0, qz = 0, qw = 1;
        if (n.has("rotation")) {
            JsonArray a = n.getAsJsonArray("rotation");
            qx = a.get(0).getAsFloat(); qy = a.get(1).getAsFloat(); qz = a.get(2).getAsFloat(); qw = a.get(3).getAsFloat();
        }
        float sx = 1, sy = 1, sz = 1;
        if (n.has("scale")) {
            JsonArray a = n.getAsJsonArray("scale");
            sx = a.get(0).getAsFloat(); sy = a.get(1).getAsFloat(); sz = a.get(2).getAsFloat();
        }
        return composeTRS(tx, ty, tz, qx, qy, qz, qw, sx, sy, sz);
    }

    private static float[] composeTRS(float tx, float ty, float tz, float x, float y, float z, float w,
                                      float sx, float sy, float sz) {
        // rotation matrix from quaternion (x,y,z,w)
        float xx = x * x, yy = y * y, zz = z * z;
        float xy = x * y, xz = x * z, yz = y * z;
        float wx = w * x, wy = w * y, wz = w * z;
        float[] m = new float[16];
        m[0]  = (1 - 2 * (yy + zz)) * sx;
        m[1]  = (2 * (xy + wz)) * sx;
        m[2]  = (2 * (xz - wy)) * sx;
        m[3]  = 0;
        m[4]  = (2 * (xy - wz)) * sy;
        m[5]  = (1 - 2 * (xx + zz)) * sy;
        m[6]  = (2 * (yz + wx)) * sy;
        m[7]  = 0;
        m[8]  = (2 * (xz + wy)) * sz;
        m[9]  = (2 * (yz - wx)) * sz;
        m[10] = (1 - 2 * (xx + yy)) * sz;
        m[11] = 0;
        m[12] = tx; m[13] = ty; m[14] = tz; m[15] = 1;
        return m;
    }

    private static float[] mul(float[] a, float[] b) {
        // column-major: result = a * b
        float[] r = new float[16];
        for (int c = 0; c < 4; c++) {
            for (int rw = 0; rw < 4; rw++) {
                float s = 0;
                for (int k = 0; k < 4; k++) s += a[k * 4 + rw] * b[c * 4 + k];
                r[c * 4 + rw] = s;
            }
        }
        return r;
    }

    private static void walk(JsonObject n, JsonArray nodes, JsonArray meshes, BufferReader r,
                             GlbModel out, float[] parent) {
        float[] world = mul(parent, localMatrix(n));
        if (n.has("mesh")) {
            int mi = n.get("mesh").getAsInt();
            JsonObject mesh = meshes.get(mi).getAsJsonObject();
            String meshName = mesh.has("name") ? mesh.get("name").getAsString() : ("mesh" + mi);
            JsonArray prims = optArr(mesh, "primitives");
            for (int pi = 0; pi < prims.size(); pi++) {
                JsonObject prim = prims.get(pi).getAsJsonObject();
                int mode = prim.has("mode") ? prim.get("mode").getAsInt() : 4;
                if (mode != 4) continue; // only TRIANGLES
                JsonObject attrs = prim.getAsJsonObject("attributes");
                float[] pos = r.readFloats(attrs.get("POSITION").getAsInt(), 3);
                float[] nrm = attrs.has("NORMAL") ? r.readFloats(attrs.get("NORMAL").getAsInt(), 3) : null;
                float[] uv  = attrs.has("TEXCOORD_0") ? r.readFloats(attrs.get("TEXCOORD_0").getAsInt(), 2) : null;
                int[] idx = prim.has("indices") ? r.readInts(prim.get("indices").getAsInt()) : null;

                int vcount = pos.length / 3;
                float[] verts = new float[vcount * STRIDE];
                for (int v = 0; v < vcount; v++) {
                    float px = pos[v * 3], py = pos[v * 3 + 1], pz = pos[v * 3 + 2];
                    // world transform point
                    float wx = world[0] * px + world[4] * py + world[8]  * pz + world[12];
                    float wy = world[1] * px + world[5] * py + world[9]  * pz + world[13];
                    float wz = world[2] * px + world[6] * py + world[10] * pz + world[14];

                    float nx = 0, ny = 0, nz = 1;
                    if (nrm != null) {
                        float lx = nrm[v * 3], ly = nrm[v * 3 + 1], lz = nrm[v * 3 + 2];
                        // normal: use upper 3x3 (ignoring non-uniform scale correction for brevity;
                        // our nodes only use uniform scale)
                        nx = world[0] * lx + world[4] * ly + world[8]  * lz;
                        ny = world[1] * lx + world[5] * ly + world[9]  * lz;
                        nz = world[2] * lx + world[6] * ly + world[10] * lz;
                        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                        if (len > 1e-8f) { nx /= len; ny /= len; nz /= len; }
                    }
                    float u = uv != null ? uv[v * 2] : 0f;
                    float vv = uv != null ? uv[v * 2 + 1] : 0f;
                    int o = v * STRIDE;
                    verts[o] = wx; verts[o + 1] = wy; verts[o + 2] = wz;
                    verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz;
                    verts[o + 6] = u; verts[o + 7] = 1f - vv; // glTF UV origin top-left → MC bottom-left
                }
                if (idx == null) {
                    idx = new int[vcount];
                    for (int i = 0; i < vcount; i++) idx[i] = i;
                }
                int matIdx = prim.has("material") ? prim.get("material").getAsInt() : -1;
                String partName = meshName + (prims.size() > 1 ? ("#" + pi) : "");
                out.parts.add(new MeshPart(partName, verts, idx, matIdx));
                for (int v = 0; v < vcount; v++) {
                    float px = verts[v * STRIDE], py = verts[v * STRIDE + 1], pz = verts[v * STRIDE + 2];
                    if (px < out.minX) out.minX = px; if (px > out.maxX) out.maxX = px;
                    if (py < out.minY) out.minY = py; if (py > out.maxY) out.maxY = py;
                    if (pz < out.minZ) out.minZ = pz; if (pz > out.maxZ) out.maxZ = pz;
                }
            }
        }
        if (n.has("children")) {
            for (JsonElement c : n.getAsJsonArray("children")) {
                walk(node(nodes, c.getAsInt()), nodes, meshes, r, out, world);
            }
        }
    }

    private static JsonArray optArr(JsonObject o, String k) {
        return o.has(k) ? o.getAsJsonArray(k) : new JsonArray();
    }

    /** Reads typed accessors out of the binary chunk. */
    private static final class BufferReader {
        private final JsonArray accessors, views;
        private final ByteBuffer buf; // little endian, indexed at absolute glb offsets
        private final byte[] glb;

        BufferReader(JsonObject root, byte[] glb, int base) {
            this.accessors = optArr(root, "accessors");
            this.views = optArr(root, "bufferViews");
            this.glb = glb;
            this.buf = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        }

        float[] readFloats(int acc, int comps) {
            JsonObject a = accessors.get(acc).getAsJsonObject();
            JsonObject v = views.get(a.get("bufferView").getAsInt()).getAsJsonObject();
            int count = a.get("count").getAsInt();
            int stride = v.has("byteStride") ? v.get("byteStride").getAsInt() : comps * 4;
            int base = v.get("byteOffset").getAsInt() + (a.has("byteOffset") ? a.get("byteOffset").getAsInt() : 0);
            float[] out = new float[count * comps];
            for (int i = 0; i < count; i++) {
                int o = base + i * stride;
                for (int c = 0; c < comps; c++) out[i * comps + c] = buf.getFloat(o + c * 4);
            }
            return out;
        }

        int[] readInts(int acc) {
            JsonObject a = accessors.get(acc).getAsJsonObject();
            JsonObject v = views.get(a.get("bufferView").getAsInt()).getAsJsonObject();
            int count = a.get("count").getAsInt();
            int ctype = a.get("componentType").getAsInt();
            int esize = ctype == 5125 ? 4 : (ctype == 5123 ? 2 : 1);
            int stride = v.has("byteStride") ? v.get("byteStride").getAsInt() : esize;
            int base = v.get("byteOffset").getAsInt() + (a.has("byteOffset") ? a.get("byteOffset").getAsInt() : 0);
            int[] out = new int[count];
            for (int i = 0; i < count; i++) {
                int o = base + i * stride;
                if (esize == 4) out[i] = buf.getInt(o);
                else if (esize == 2) out[i] = buf.getShort(o) & 0xFFFF;
                else out[i] = buf.get(o) & 0xFF;
            }
            return out;
        }
    }
}