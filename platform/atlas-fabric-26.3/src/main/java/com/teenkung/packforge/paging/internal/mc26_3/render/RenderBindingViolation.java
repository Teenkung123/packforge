package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** A bounded diagnostic sample; it is intentionally independent of Fabric report DTOs. */
public record RenderBindingViolation(
        String route,
        SpritePhysicalBinding binding,
        Identifier selectedTextureId,
        String reason,
        String threadName
) {
    public RenderBindingViolation {
        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(selectedTextureId, "selectedTextureId");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(threadName, "threadName");
    }
}
