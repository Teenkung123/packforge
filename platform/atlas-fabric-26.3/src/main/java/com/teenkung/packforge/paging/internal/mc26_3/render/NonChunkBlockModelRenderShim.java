package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Keeps the non-chunk block-model submission path on the same physical atlas
 * page as the UVs stored in each baked quad.
 */
public final class NonChunkBlockModelRenderShim {

    private static final Direction[] DIRECTIONS = Direction.values();

    private NonChunkBlockModelRenderShim() {
    }

    public static void submit(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            RenderType semanticRenderType,
            List<BlockStateModelPart> modelParts,
            int[] tintLayers,
            int light,
            int overlay,
            int color,
            OriginalSubmission original
    ) {
        RuntimeHookAudit.record("nonChunkBlockModelSubmit");
        Partition partition = partition(modelParts);
        if (!partition.hasSidePages()) {
            partition.groups().forEach(group -> auditGroup(
                    group,
                    RenderBindingAudit.Outcome.PAGE_ZERO,
                    semanticRenderType,
                    semanticRenderType
            ));
            original.submit(collector, poseStack, semanticRenderType, modelParts, tintLayers, light, overlay, color);
            return;
        }

        RenderBindingAudit.nonChunkSubmission(partition.groups().size());
        for (PageGroup group : partition.groups()) {
            SpritePhysicalBinding binding = representativeBinding(group);
            RenderType physicalRenderType = semanticRenderType;
            RenderBindingAudit.Outcome outcome = RenderBindingAudit.Outcome.PAGE_ZERO;
            if (binding != null && !binding.isPageZero()) {
                if (!isConsistentSidePageGroup(group, binding)
                        || group.layer() == ChunkSectionLayer.TRANSLUCENT) {
                    RenderBindingAudit.managedSidePageOriginalFallback(
                            binding,
                            "non_chunk_block_group",
                            semanticRenderType
                    );
                    outcome = RenderBindingAudit.Outcome.UNSUPPORTED;
                } else {
                    PhysicalRenderTypeRetexturer.Selection selection =
                            PhysicalRenderTypeRetexturer.selectDeclaredFamilyTexture(
                                    RenderRoute.BLOCK_MODEL,
                                    semanticRenderType,
                                    binding,
                                    AtlasFamilyRegistry.BLOCKS.canonicalTextureId()
                            );
                    if (selection.canRetexture()) {
                        physicalRenderType = selection.renderType();
                        outcome = selection.outcome() == PhysicalRenderTypeRetexturer.Outcome.RETEXTURED
                                ? RenderBindingAudit.Outcome.RETEXTURED
                                : RenderBindingAudit.Outcome.ALREADY_PHYSICAL;
                        RenderBindingAudit.nonChunkBlockPhysicalGroup(binding);
                    } else {
                        RenderBindingAudit.managedSidePageOriginalFallback(
                                binding,
                                "non_chunk_block_group",
                                semanticRenderType
                        );
                        outcome = selection.outcome()
                                == PhysicalRenderTypeRetexturer.Outcome.AMBIGUOUS_TEXTURE_SLOT
                                ? RenderBindingAudit.Outcome.AMBIGUOUS
                                : RenderBindingAudit.Outcome.UNSUPPORTED;
                    }
                }
            }
            auditGroup(
                    group,
                    outcome,
                    semanticRenderType,
                    physicalRenderType
            );
            group.bindings().forEach(groupBinding ->
                    RenderBindingAudit.nonChunkBlock(groupBinding, group.textureId()));
            original.submit(
                    collector,
                    poseStack,
                    physicalRenderType,
                    group.parts(),
                    tintLayers,
                    light,
                    overlay,
                    color
            );
        }
    }

    private static SpritePhysicalBinding representativeBinding(PageGroup group) {
        return group.bindings().stream().findFirst().orElse(null);
    }

    static boolean isConsistentSidePageGroup(
            PageGroup group,
            SpritePhysicalBinding representative
    ) {
        long activeGeneration = AtlasPageRegistry.instance().generation();
        boolean consistent = representative.family().equals(AtlasFamilyRegistry.BLOCKS)
                && representative.logicalTextureId().equals(
                        AtlasFamilyRegistry.BLOCKS.canonicalTextureId()
                )
                && PhysicalRenderTypeRetexturer.isCurrentGeneration(
                        representative,
                        activeGeneration
                )
                && group.textureId().equals(representative.physicalTextureId())
                && group.bindings().stream().allMatch(binding ->
                        binding.family().equals(representative.family())
                                && binding.generation() == representative.generation()
                                && binding.logicalTextureId().equals(
                                representative.logicalTextureId()
                        )
                                && binding.physicalTextureId().equals(
                                representative.physicalTextureId()
                        )
                );
        if (!consistent) {
            RenderBindingAudit.staleDeclaredRoute(
                    representative,
                    "non_chunk_block_group"
            );
        }
        return consistent;
    }

    private static void auditGroup(
            PageGroup group,
            RenderBindingAudit.Outcome outcome,
            RenderType original,
            RenderType selected
    ) {
        SpritePhysicalBinding binding = group.bindings().stream().findFirst().orElse(null);
        if (binding == null) {
            return;
        }
        RenderBindingAudit.route(
                RenderRoute.BLOCK_MODEL,
                outcome,
                binding,
                original.toString(),
                PhysicalRenderTypeRetexturer.describeTextureBindings(original),
                selected.toString(),
                PhysicalRenderTypeRetexturer.describeTextureBindings(selected),
                null
        );
    }

    static Partition partition(List<BlockStateModelPart> modelParts) {
        Objects.requireNonNull(modelParts, "modelParts");
        LinkedHashMap<GroupKey, PageAccumulator> pages = new LinkedHashMap<>();
        boolean hasSidePages = false;

        for (BlockStateModelPart part : modelParts) {
            LinkedHashMap<GroupKey, PartAccumulator> partPages = new LinkedHashMap<>();
            hasSidePages |= collect(part, null, partPages);
            for (Direction direction : DIRECTIONS) {
                hasSidePages |= collect(part, direction, partPages);
            }
            for (Map.Entry<GroupKey, PartAccumulator> entry : partPages.entrySet()) {
                PageAccumulator page = pages.computeIfAbsent(entry.getKey(), ignored -> new PageAccumulator());
                page.parts.add(entry.getValue().toPart(part));
                page.bindings.addAll(entry.getValue().bindings);
            }
        }

        List<PageGroup> groups = pages.entrySet().stream()
                .map(entry -> new PageGroup(
                        entry.getKey().textureId(),
                        entry.getKey().layer(),
                        List.copyOf(entry.getValue().parts),
                        List.copyOf(entry.getValue().bindings)
                ))
                .toList();
        return new Partition(hasSidePages, groups);
    }

    private static boolean collect(
            BlockStateModelPart part,
            Direction direction,
            LinkedHashMap<GroupKey, PartAccumulator> partPages
    ) {
        boolean hasSidePages = false;
        for (BakedQuad quad : part.getQuads(direction)) {
            SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(quad.materialInfo().sprite()).orElse(null);
            Identifier texture = binding == null
                    ? quad.materialInfo().sprite().atlasLocation()
                    : binding.physicalTextureId();
            ChunkSectionLayer layer = Objects.requireNonNull(
                    quad.materialInfo().layer(),
                    "A non-chunk block quad is missing its semantic layer"
            );
            PartAccumulator accumulator = partPages.computeIfAbsent(
                    new GroupKey(texture, layer),
                    ignored -> new PartAccumulator()
            );
            accumulator.quads.computeIfAbsent(direction, ignored -> new ArrayList<>()).add(quad);
            if (binding != null) {
                accumulator.bindings.add(binding);
                hasSidePages |= !binding.isPageZero();
            }
        }
        return hasSidePages;
    }

    @FunctionalInterface
    public interface OriginalSubmission {
        void submit(
                SubmitNodeCollector collector,
                PoseStack poseStack,
                RenderType renderType,
                List<BlockStateModelPart> modelParts,
                int[] tintLayers,
                int light,
                int overlay,
                int color
        );
    }

    record Partition(boolean hasSidePages, List<PageGroup> groups) {
    }

    record PageGroup(
            Identifier textureId,
            ChunkSectionLayer layer,
            List<BlockStateModelPart> parts,
            List<SpritePhysicalBinding> bindings
    ) {
    }

    private record GroupKey(Identifier textureId, ChunkSectionLayer layer) {
    }

    private static final class PageAccumulator {
        private final List<BlockStateModelPart> parts = new ArrayList<>();
        private final List<SpritePhysicalBinding> bindings = new ArrayList<>();
    }

    private static final class PartAccumulator {
        private final Map<Direction, List<BakedQuad>> quads = new HashMap<>();
        private final List<SpritePhysicalBinding> bindings = new ArrayList<>();

        private BlockStateModelPart toPart(BlockStateModelPart original) {
            Map<Direction, List<BakedQuad>> immutableQuads = new HashMap<>();
            quads.forEach((direction, values) -> immutableQuads.put(direction, List.copyOf(values)));
            return new FilteredPart(original, immutableQuads);
        }
    }

    private record FilteredPart(
            BlockStateModelPart original,
            Map<Direction, List<BakedQuad>> quads
    ) implements BlockStateModelPart {

        @Override
        public List<BakedQuad> getQuads(Direction direction) {
            return quads.getOrDefault(direction, Collections.emptyList());
        }

        @Override
        public boolean useAmbientOcclusion() {
            return original.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return original.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return original.materialFlags();
        }
    }
}
