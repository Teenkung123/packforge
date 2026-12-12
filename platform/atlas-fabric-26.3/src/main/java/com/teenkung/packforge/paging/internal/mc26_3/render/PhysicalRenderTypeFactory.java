package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamily;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Creates render types from the physical texture selected during UV baking. */
public final class PhysicalRenderTypeFactory {
    private static final Map<Key, RenderType> ITEM_TYPES = new ConcurrentHashMap<>();
    private PhysicalRenderTypeFactory() {}

    public static Selection item(SpritePhysicalBinding binding, boolean translucent) {
        Identifier texture = binding.physicalTextureId();
        RenderType type;
        if (binding.isPageZero()) {
            type = binding.family().equals(AtlasFamilyRegistry.BLOCKS)
                    ? (translucent ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet())
                    : (translucent ? Sheets.translucentItemSheet() : Sheets.cutoutItemSheet());
        } else {
            type = ITEM_TYPES.computeIfAbsent(new Key(binding.family(), texture, translucent),
                    key -> translucent ? RenderTypes.itemTranslucent(key.texture()) : RenderTypes.itemCutout(key.texture()));
        }
        return new Selection(type, texture);
    }

    public static void clear() { ITEM_TYPES.clear(); }

    public record Selection(RenderType renderType, Identifier textureId) {}
    private record Key(AtlasFamily family, Identifier texture, boolean translucent) {}
}
