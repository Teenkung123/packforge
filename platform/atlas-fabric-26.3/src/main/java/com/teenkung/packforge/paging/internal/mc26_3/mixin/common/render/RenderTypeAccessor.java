package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderType.class)
public interface RenderTypeAccessor {

    @Accessor("state")
    RenderSetup resourcepackunbounded$getState();

    @Invoker("create")
    static RenderType resourcepackunbounded$create(String name, RenderSetup setup) {
        throw new AssertionError();
    }
}
