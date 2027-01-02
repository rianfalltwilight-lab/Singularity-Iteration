// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.Mesh;
import java.nio.ByteBuffer;

/** The form in which vertices go to the graphics card: 24 bytes. Place 3 float, facing 3 signed bytes, material 1 byte, skin 2 short (1/64 block), light 4 bytes. */
public final class Pack {
    public static final int SIZE = 24;
    private Pack() { }
    public static void vertices(Mesh m, ByteBuffer out) {
        for (int i = 0; i < m.vertices; i++) out.putFloat(m.pos[3 * i]).putFloat(m.pos[3 * i + 1]).putFloat(m.pos[3 * i + 2])
            .put(s(m.nor[3 * i])).put(s(m.nor[3 * i + 1])).put(s(m.nor[3 * i + 2])).put(m.mat[i]).putShort(t(m.uv[2 * i])).putShort(t(m.uv[2 * i + 1])).put(m.light[i]).put(m.lamp[i]).put(m.warm[i]).put((byte) 0);
    }
    private static byte s(float f) { return (byte) Math.round(Math.clamp(f, -1, 1) * 127); }
    private static short t(float f) { return (short) Math.clamp(Math.round(f * 64), -32767, 32767); }
}
