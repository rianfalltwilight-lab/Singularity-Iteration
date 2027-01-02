// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

/** A number of a plant that others see. A few dozen of them are all that goes over the network; each moving part is worked out from them. */
public record Channel(String id, Kind kind, float most) {
    public enum Kind {
        /** Between two readings it runs straight. */ VALUE,
        /** Turns for each second: the viewer adds up the angle himself. */ SPIN,
        /** A step: it holds until the next reading. */ STATE
    }
    public static Channel value(String id, double most) { return new Channel(id, Kind.VALUE, (float) most); }
    public static Channel spin(String id, double most) { return new Channel(id, Kind.SPIN, (float) most); }
    public static Channel state(String id) { return new Channel(id, Kind.STATE, 255); }
}
