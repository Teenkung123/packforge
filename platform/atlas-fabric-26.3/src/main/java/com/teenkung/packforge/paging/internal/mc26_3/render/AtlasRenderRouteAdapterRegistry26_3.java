package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.api.RenderRoutePolicy;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Version-pinned adapter registry. Registration is mutable only between reload
 * snapshots; rendering reads one immutable snapshot and never initiates reloads.
 */
public final class AtlasRenderRouteAdapterRegistry26_3 {

    private static final Map<String, AtlasRenderRouteAdapter26_3> REGISTERED =
            new LinkedHashMap<>();
    private static volatile ActiveSnapshot active = new ActiveSnapshot(-1L, Map.of());

    private AtlasRenderRouteAdapterRegistry26_3() {
    }

    public static synchronized void register(AtlasRenderRouteAdapter26_3 adapter) {
        Objects.requireNonNull(adapter, "adapter");
        String adapterId = requireText(adapter.adapterId(), "adapterId");
        requireText(adapter.version(), "version");
        String routeId = requireText(adapter.routeId(), "routeId");
        requireText(adapter.declaredTextureSlot(), "declaredTextureSlot");
        if (adapter.policy() != RenderRoutePolicy.CUSTOM_ADAPTER) {
            throw new IllegalArgumentException(
                    "Runtime adapter must use CUSTOM_ADAPTER policy: " + routeId
            );
        }
        AtlasRenderRouteAdapter26_3 previous = REGISTERED.putIfAbsent(routeId, adapter);
        if (previous != null) {
            throw new IllegalArgumentException(
                    "Render route already has an adapter: " + routeId
                            + " (" + previous.adapterId() + " vs " + adapterId + ")"
            );
        }
    }

    public static synchronized ActiveSnapshot activateSnapshot(long generation) {
        if (generation < 0) {
            throw new IllegalArgumentException("generation must not be negative");
        }
        active = new ActiveSnapshot(generation, Map.copyOf(REGISTERED));
        return active;
    }

    public static RenderType retextureOrOriginal(
            String routeId,
            RenderType original,
            TextureAtlasSprite physicalSprite
    ) {
        Objects.requireNonNull(routeId, "routeId");
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(physicalSprite, "physicalSprite");
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(physicalSprite).orElse(null);
        if (binding == null || binding.isPageZero()) {
            return original;
        }
        ActiveSnapshot snapshot = active;
        AtlasRenderRouteAdapter26_3 adapter = snapshot.adapters().get(routeId);
        if (adapter == null || binding.generation() != snapshot.generation()) {
            RenderBindingAudit.managedSidePageOriginalFallback(
                    binding,
                    "external_adapter_" + routeId,
                    original
            );
            return original;
        }
        try {
            RenderType candidate = adapter.retexture(
                    original,
                    physicalSprite,
                    adapter.declaredTextureSlot()
            ).orElse(null);
            if (candidate == null) {
                RenderBindingAudit.managedSidePageOriginalFallback(
                        binding,
                        "external_adapter_" + routeId,
                        original
                );
                return original;
            }
            PhysicalRenderTypeRetexturer.Selection selection =
                    PhysicalRenderTypeRetexturer.selectDeclaredFamilyTexture(
                            RenderRoute.EXTERNAL_DECLARED_ADAPTER,
                            candidate,
                            binding,
                            binding.logicalTextureId(),
                            adapter.declaredTextureSlot()
                    );
            if (!selection.canRetexture()) {
                RenderBindingAudit.managedSidePageOriginalFallback(
                        binding,
                        "external_adapter_" + routeId,
                        original
                );
                return original;
            }
            RenderBindingAudit.explicitAdapterRetexture(binding, adapter.adapterId());
            return selection.renderType();
        } catch (RuntimeException failure) {
            RenderBindingAudit.managedSidePageOriginalFallback(
                    binding,
                    "external_adapter_" + routeId,
                    original
            );
            return original;
        }
    }

    public static ActiveSnapshot snapshot() {
        return active;
    }

    static synchronized void clearForTests() {
        REGISTERED.clear();
        active = new ActiveSnapshot(-1L, Map.of());
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public record ActiveSnapshot(
            long generation,
            Map<String, AtlasRenderRouteAdapter26_3> adapters
    ) {
        public ActiveSnapshot {
            adapters = Map.copyOf(adapters);
        }
    }
}
