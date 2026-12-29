package com.precisionsidearms.render;

import com.precisionsidearms.PrecisionSidearmsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight zero-dependency Wavefront .obj mesh loader that preserves named object
 * groups ('o <part>') with smooth normals and UVs for independent bone articulation.
 */
public final class ObjMeshLoader {

    public record Vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz) {}

    public record Triangle(Vertex a, Vertex b, Vertex c) {}

    public static final class ArticulatedMesh {
        private final Map<String, List<Triangle>> parts;

        public ArticulatedMesh(Map<String, List<Triangle>> parts) {
            this.parts = parts;
        }

        public List<Triangle> getPart(String name) {
            return parts.getOrDefault(name, Collections.emptyList());
        }

        public boolean isEmpty() {
            return parts.isEmpty();
        }
    }

    private static final Map<Identifier, ArticulatedMesh> CACHE = new HashMap<>();

    public static void clearCache() {
        CACHE.clear();
    }

    public static ArticulatedMesh getOrLoad(Identifier meshId) {
        return CACHE.computeIfAbsent(meshId, ObjMeshLoader::loadFromResources);
    }

    private static ArticulatedMesh loadFromResources(Identifier meshId) {
        Optional<Resource> resOpt = Minecraft.getInstance().getResourceManager().getResource(meshId);
        if (resOpt.isEmpty()) {
            PrecisionSidearmsMod.LOGGER.error("Missing 3D weapon mesh resource: {}", meshId);
            return new ArticulatedMesh(Collections.emptyMap());
        }

        List<float[]> positions = new ArrayList<>(4096);
        List<float[]> uvs = new ArrayList<>(4096);
        List<float[]> normals = new ArrayList<>(4096);
        Map<String, List<Triangle>> groups = new HashMap<>();
        String currentGroup = "frame";

        try (BufferedReader reader = resOpt.get().openAsReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                if (line.startsWith("v ")) {
                    String[] p = line.split("\s+");
                    positions.add(new float[]{
                            Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])
                    });
                } else if (line.startsWith("vt ")) {
                    String[] p = line.split("\s+");
                    uvs.add(new float[]{
                            Float.parseFloat(p[1]), 1.0f - Float.parseFloat(p[2])
                    });
                } else if (line.startsWith("vn ")) {
                    String[] p = line.split("\s+");
                    normals.add(new float[]{
                            Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])
                    });
                } else if (line.startsWith("o ") || line.startsWith("g ")) {
                    currentGroup = line.substring(2).trim();
                    groups.computeIfAbsent(currentGroup, k -> new ArrayList<>());
                } else if (line.startsWith("f ")) {
                    String[] p = line.split("\s+");
                    if (p.length >= 4) {
                        Vertex v0 = parseFaceVertex(p[1], positions, uvs, normals);
                        for (int i = 2; i < p.length - 1; i++) {
                            Vertex v1 = parseFaceVertex(p[i], positions, uvs, normals);
                            Vertex v2 = parseFaceVertex(p[i + 1], positions, uvs, normals);
                            groups.computeIfAbsent(currentGroup, k -> new ArrayList<>())
                                    .add(new Triangle(v0, v1, v2));
                        }
                    }
                }
            }
        } catch (IOException e) {
            PrecisionSidearmsMod.LOGGER.error("Failed to parse OBJ mesh {}", meshId, e);
        }

        return new ArticulatedMesh(groups);
    }

    private static Vertex parseFaceVertex(String token, List<float[]> pos, List<float[]> uv, List<float[]> nrm) {
        String[] idx = token.split("/");
        float[] p = pos.get(Integer.parseInt(idx[0]) - 1);
        float[] t = (idx.length > 1 && !idx[1].isEmpty()) ? uv.get(Integer.parseInt(idx[1]) - 1) : new float[]{0f, 0f};
        float[] n = (idx.length > 2 && !idx[2].isEmpty()) ? nrm.get(Integer.parseInt(idx[2]) - 1) : new float[]{0f, 1f, 0f};
        return new Vertex(p[0], p[1], p[2], t[0], t[1], n[0], n[1], n[2]);
    }
}
