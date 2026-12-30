// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.machine.WorkshopEffects;
import com.mojang.blaze3d.audio.Library;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Library.class)
public abstract class WorkshopLibraryMixin {
    // Sound executor drained, both channel pools already destroyed, old context still current.
    @Inject(method = "cleanup", at = @At(value = "INVOKE",
        target = "Lorg/lwjgl/openal/ALC10;alcDestroyContext(J)V", remap = false), require = 0)
    private void si$releaseWorkshopEffects(CallbackInfo ci) {
        WorkshopEffects.release();
    }
}
