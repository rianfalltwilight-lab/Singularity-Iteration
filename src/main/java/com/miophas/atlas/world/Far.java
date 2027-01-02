// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;

/** A module's look reaches further than the next block. The client hangs itself in here to draw the wider surroundings again. */
public final class Far {
    public static Consumer<BlockPos> client = p -> { };
    private Far() { }
    public static void changed(BlockPos p) { client.accept(p); }
}
