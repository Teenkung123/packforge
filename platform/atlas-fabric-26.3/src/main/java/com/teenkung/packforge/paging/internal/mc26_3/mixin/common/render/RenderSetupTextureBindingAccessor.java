package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.mojang.renderpearl.api.textures.GpuSampler;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
public interface RenderSetupTextureBindingAccessor {

    @Accessor("location")
    Identifier resourcepackunbounded$getLocation();

    @Accessor("sampler")
    Supplier<GpuSampler> resourcepackunbounded$getSampler();
}
