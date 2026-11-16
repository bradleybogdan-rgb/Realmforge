package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Indexed texture coordinates and a compact four-weight skin exported from the supplied mesh. */
final class DragonMesh {
    private static final int MAGIC = 0x52464431;

    private record Point(Vector3f position, Vector3f normal, int[] joint, int[] weight) {}
    private record Corner(int index, float u, float v) {}
    private final Point[] points;
    private final Corner[] corners;
    final DragonJoint[] joints;
    private final float[] deformed;
    private final Vector3f sample = new Vector3f();

    private DragonMesh(DragonJoint[] joints, Point[] points, Corner[] corners) {
        this.points = points;
        this.corners = corners;
        this.joints = joints;
        deformed = new float[points.length * 6];
    }

    static DragonMesh load(InputStream input, int expectedJoints) throws IOException {
        try (var data = new DataInputStream(new BufferedInputStream(input))) {
            if (data.readInt() != MAGIC) throw new IOException("Unsupported dragon mesh format");
            int joints = data.readInt(), vertices = data.readInt(), triangles = data.readInt();
            if (joints != expectedJoints || vertices < 3 || vertices > 25_000 || triangles < 1 || triangles > 15_000)
                throw new IOException("Dragon mesh count is outside its expected range");
            var bones = new DragonJoint[joints];
            for (int i = 0; i < joints; i++) {
                int parent = data.readInt();
                if (i == 0 ? parent != -1 : parent < 0 || parent >= i) throw new IOException("Invalid dragon joint parent");
                bones[i] = new DragonJoint(parent, vector(data), vector(data));
            }
            var points = new Point[vertices];
            for (int i = 0; i < vertices; i++) {
                Vector3f position = vector(data), normal = vector(data);
                int[] joint = new int[4], weight = new int[4];
                int total = 0;
                for (int j = 0; j < 4; j++) {
                    joint[j] = data.readUnsignedByte();
                    if (joint[j] >= joints) throw new IOException("Dragon vertex has an invalid joint");
                }
                for (int j = 0; j < 4; j++) total += (weight[j] = data.readUnsignedByte());
                if (total != 255) throw new IOException("Dragon vertex skin weights do not sum to one");
                points[i] = new Point(position, normal, joint, weight);
            }
            var corners = new Corner[triangles * 3];
            for (int i = 0; i < corners.length; i++) {
                int index = data.readInt();
                if (index < 0 || index >= vertices) throw new IOException("Invalid dragon triangle index");
                corners[i] = new Corner(index, scalar(data), scalar(data));
            }
            if (data.read() != -1) throw new IOException("Trailing dragon mesh data");
            return new DragonMesh(bones, points, corners);
        }
    }

    private static float scalar(DataInputStream data) throws IOException {
        float value = data.readFloat();
        if (!Float.isFinite(value)) throw new IOException("Nonfinite dragon geometry");
        return value;
    }

    private static Vector3f vector(DataInputStream data) throws IOException {
        return new Vector3f(scalar(data), scalar(data), scalar(data));
    }

    void draw(PoseStack.Pose pose, VertexConsumer output, int light, int overlay, Matrix4f[] transforms) {
        for (int i = 0; i < points.length; i++) {
            Point point = points[i];
            float x=0, y=0, z=0, nx=0, ny=0, nz=0;
            for (int j = 0; j < 4; j++) {
                float amount = point.weight[j] / 255f;
                if (amount == 0) continue;
                var transform = transforms[point.joint[j]];
                transform.transformPosition(point.position, sample);
                x += sample.x * amount; y += sample.y * amount; z += sample.z * amount;
                transform.transformDirection(point.normal, sample);
                nx += sample.x * amount; ny += sample.y * amount; nz += sample.z * amount;
            }
            sample.set(nx, ny, nz);
            if (sample.lengthSquared() > .0001f) sample.normalize();
            else sample.set(0, 0, 1);
            int start = i * 6;
            deformed[start] = x; deformed[start+1] = y; deformed[start+2] = z;
            deformed[start+3] = sample.x; deformed[start+4] = sample.y; deformed[start+5] = sample.z;
        }
        for (int i = 0; i < corners.length; i += 3) {
            vertex(pose, output, corners[i], light, overlay);
            vertex(pose, output, corners[i+1], light, overlay);
            vertex(pose, output, corners[i+2], light, overlay);
            // Minecraft's entity layer uses quads. The second half is degenerate.
            vertex(pose, output, corners[i+2], light, overlay);
        }
    }

    private void vertex(PoseStack.Pose pose, VertexConsumer output, Corner corner, int light, int overlay) {
        int p = corner.index * 6;
        output.addVertex(pose.pose(), deformed[p], deformed[p+1], deformed[p+2]).setColor(255,255,255,255)
                .setUv(corner.u, corner.v).setOverlay(overlay).setLight(light)
                .setNormal(pose, deformed[p+3], deformed[p+4], deformed[p+5]);
    }
}
