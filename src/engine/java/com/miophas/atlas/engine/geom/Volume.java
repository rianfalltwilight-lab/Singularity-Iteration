// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What a shape fills, in its own coordinates, for finding the blocks of a building. */
public final class Volume {
    @FunctionalInterface public interface Inside { boolean test(float x, float y, float z); }

    final Matrix4f back;
    final Inside inside;
    final float[] box = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};

    Volume(Matrix4f place, float x0, float y0, float z0, float x1, float y1, float z1, Inside inside) {
        back = new Matrix4f(place).invertAffine();
        this.inside = inside;
        var v = new Vector3f();
        for (int i = 0; i < 8; i++) {
            place.transformPosition(v.set((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1));
            box[0] = Math.min(box[0], v.x); box[1] = Math.min(box[1], v.y); box[2] = Math.min(box[2], v.z);
            box[3] = Math.max(box[3], v.x); box[4] = Math.max(box[4], v.y); box[5] = Math.max(box[5], v.z);
        }
    }

    boolean contains(Vector3f at) { back.transformPosition(at); return inside.test(at.x, at.y, at.z); }
}
