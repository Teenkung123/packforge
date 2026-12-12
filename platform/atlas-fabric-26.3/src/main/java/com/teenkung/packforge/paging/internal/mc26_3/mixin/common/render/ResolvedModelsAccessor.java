package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(targets = "net.minecraft.client.resources.model.ModelManager$ResolvedModels")
public interface ResolvedModelsAccessor {

    @Accessor("models")
    Map<Identifier, ResolvedModel> resourcepackunbounded$models();
}
