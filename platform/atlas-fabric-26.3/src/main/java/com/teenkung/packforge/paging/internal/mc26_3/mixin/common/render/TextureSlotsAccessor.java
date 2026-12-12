package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(TextureSlots.class)
public interface TextureSlotsAccessor {

    @Accessor("resolvedValues")
    Map<String, Material> resourcepackunbounded$resolvedValues();
}
