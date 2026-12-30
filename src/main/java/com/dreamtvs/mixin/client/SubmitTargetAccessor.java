package com.dreamtvs.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
//? if >=26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.gen.Accessor;
*///?}

/**
 * The game's draw list behind DD's draw target, for the CRT overlay ({@code CrtOverlay}). A DD client internal
 * (1.10.13) that only exists on 26.x; elsewhere this mixin has no target and does nothing.
 */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.compat.render.draw.SubmitTarget", remap = false)
public interface SubmitTargetAccessor {
    //? if >=26.1 {
    /*@Accessor(value = "stack", remap = false)
    PoseStack dreamtvs$stack();

    @Accessor(value = "collector", remap = false)
    SubmitNodeCollector dreamtvs$collector();
    *///?}
}
