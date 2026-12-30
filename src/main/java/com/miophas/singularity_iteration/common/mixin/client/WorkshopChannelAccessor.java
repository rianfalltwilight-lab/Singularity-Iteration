// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read only inside a sound-executor callback for this channel. */
@Mixin(Channel.class)
public interface WorkshopChannelAccessor {
    @Accessor("source") int si$workshopSource();
}
