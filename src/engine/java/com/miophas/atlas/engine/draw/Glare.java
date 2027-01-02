// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.draw;

import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.geom.Grid;
import com.miophas.atlas.engine.geom.Quads;
import com.miophas.atlas.engine.geom.Skin;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The light that a star throws on the walls around it: every face that can see it once more, as light only. Made once for a building; how bright it is, is a matter of each picture. */
public final class Glare {
    /** Corners of 16 bytes: place as in the drawing turned by {@code turn}, and the warm light of the full star. Faces that get less than {@code least} are left out. */
    public static ByteBuffer of(Drawing d, Drawing.Spot star, Matrix4f turn, float power, float far, float least) {
        var grid = d.grid(false); var skin = new Skin(grid); var q = new Quads(); var out = ByteBuffer.allocate(1 << 20).order(ByteOrder.nativeOrder()); var v = new Vector3f();
        for (var z : d.zones) { var c = z.cells(); for (int i = 0; i < c.size(); i++) { float dx = star.x() - c.x[i] - 0.5f, dy = star.y() - c.y[i] - 0.5f, dz = star.z() - c.z[i] - 0.5f, l = dx * dx + dy * dy + dz * dz; if (l > far * far) continue; int s = grid.at(c.x[i], c.y[i], c.z[i]); if (s < 0) continue; q.clear();
            for (int f = 0; f < 6; f++) { int[] o = com.miophas.atlas.engine.geom.Kind.OUT[f]; if (o[0] * dx + o[1] * dy + o[2] * dz <= 0) continue; if (!sees(grid, c.x[i] + 0.5f + o[0] * 0.52f, c.y[i] + 0.5f + o[1] * 0.52f, c.z[i] + 0.5f + o[2] * 0.52f, star.x(), star.y(), star.z(), star.dx())) continue; skin.face(c.x[i], c.y[i], c.z[i], f, s, q, null); }
            for (int k = 0; k < q.count; k++) { float[] e = new float[4]; float most = 0; for (int j = 0; j < 4; j++) { int p = 12 * k + 3 * j; float ax = star.x() - q.at[p], ay = star.y() - q.at[p + 1], az = star.z() - q.at[p + 2], r = (float) Math.sqrt(ax * ax + ay * ay + az * az); e[j] = Math.max(0, (ax * q.way[3 * k] + ay * q.way[3 * k + 1] + az * q.way[3 * k + 2]) / r) * power * power / (power * power + r * r) * Math.max(0, 1 - r / far); most = Math.max(most, e[j]); }
                if (most < least) continue; if (out.remaining() < 64) { var b = ByteBuffer.allocate(out.capacity() * 2).order(ByteOrder.nativeOrder()); out.flip(); b.put(out); out = b; }
                for (int j = 0; j < 4; j++) { int p = 12 * k + 3 * j; turn.transformPosition(q.at[p], q.at[p + 1], q.at[p + 2], v); Mesh.plain(out, out.position(), v.x, v.y, v.z, Mesh.tint(0xFFC48A, Math.min(1, e[j]) * q.tone[k], 255)); out.position(out.position() + 16); } } } }
        return out.flip();
    }
    /** Whether the way to a place is free, up to {@code stop} before it. */
    public static boolean sees(Grid grid, float x, float y, float z, float tx, float ty, float tz, float stop) { float dx = tx - x, dy = ty - y, dz = tz - z, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz); int n = (int) ((l - stop) * 1.5f); for (int i = 1; i < n; i++) { float t = (i / 1.5f + 0.3f) / l; if (Grid.hides(grid.at((int) Math.floor(x + dx * t), (int) Math.floor(y + dy * t), (int) Math.floor(z + dz * t)))) return false; } return true; }
    private Glare() { }
}
