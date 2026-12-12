package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.api.TerrainSemanticAdvisor;
import com.teenkung.packforge.paging.internal.api.TerrainSemanticDeclaration;
import com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render.ResolvedModelsAccessor;
import com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render.TextureSlotsAccessor;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Classifies only model dependencies reachable from block-state roots. Item
 * roots are deliberately absent from this input.
 */
public final class CuboidTerrainSemanticAnalyzer {
    private static final int MAX_MODEL_EXAMPLES = 8;
    private static final int MAX_REGIONS_PER_SPRITE = 64;

    private CuboidTerrainSemanticAnalyzer() {
    }

    public static TerrainSemanticUsageSnapshot analyze(
            Map<Identifier, UnbakedModel> unbakedModels,
            BlockStateModelLoader.LoadedModels blockRoots,
            Object resolvedModels,
            List<TerrainSemanticAdvisor> advisors
    ) {
        Map<Identifier, ResolvedModel> resolved =
                ((ResolvedModelsAccessor) resolvedModels).resourcepackunbounded$models();
        Set<Identifier> terrainModelIds = collectTerrainModelIds(unbakedModels, blockRoots.models().values());
        Map<Identifier, MutableUsage> usages = new LinkedHashMap<>();

        for (Identifier modelId : terrainModelIds) {
            ResolvedModel model = resolved.get(modelId);
            if (model == null) {
                continue;
            }
            boolean advisorHandled = applyAdvisors(modelId, advisors, usages);
            TextureSlots slots = model.getTopTextureSlots();
            UnbakedGeometry geometry = model.getTopGeometry();
            if (geometry instanceof UnbakedCuboidGeometry cuboid) {
                inspectCuboid(modelId, cuboid, slots, usages);
            } else if (!advisorHandled) {
                inspectUnknownGeometry(modelId, slots, usages);
            }
        }

        Map<Identifier, TerrainSpriteUsage> completed =
                new LinkedHashMap<>(TerrainSemanticUsageSnapshot.bootstrap().usages());
        usages.forEach((id, usage) -> completed.merge(id, usage.freeze(id),
                CuboidTerrainSemanticAnalyzer::merge));
        return new TerrainSemanticUsageSnapshot(completed);
    }

    private static Set<Identifier> collectTerrainModelIds(
            Map<Identifier, UnbakedModel> models,
            Collection<BlockStateModel.UnbakedRoot> roots
    ) {
        LinkedHashSet<Identifier> result = new LinkedHashSet<>();
        Deque<Identifier> pending = new ArrayDeque<>();
        roots.forEach(root -> root.resolveDependencies(pending::addLast));
        while (!pending.isEmpty()) {
            Identifier id = pending.removeFirst();
            if (!result.add(id)) {
                continue;
            }
            UnbakedModel model = models.get(id);
            if (model != null && model.parent() != null) {
                pending.addLast(model.parent());
            }
        }
        return Set.copyOf(result);
    }

    private static boolean applyAdvisors(
            Identifier modelId,
            List<TerrainSemanticAdvisor> advisors,
            Map<Identifier, MutableUsage> usages
    ) {
        boolean handled = false;
        for (TerrainSemanticAdvisor advisor : advisors) {
            Optional<TerrainSemanticDeclaration> declared = advisor.declarationFor(modelId.toString());
            if (declared.isEmpty()) {
                continue;
            }
            handled = true;
            TerrainSemanticDeclaration declaration = declared.get();
            for (ResourceKey sprite : declaration.translucentTerrainSprites()) {
                Identifier id = Identifier.parse(sprite.toString());
                usages.computeIfAbsent(id, ignored -> new MutableUsage())
                        .markDeclared(modelId.toString());
            }
        }
        return handled;
    }

    private static void inspectCuboid(
            Identifier modelId,
            UnbakedCuboidGeometry geometry,
            TextureSlots slots,
            Map<Identifier, MutableUsage> usages
    ) {
        for (CuboidModelElement element : geometry.elements()) {
            for (Map.Entry<Direction, CuboidFace> entry : element.faces().entrySet()) {
                CuboidFace face = entry.getValue();
                Material material = slots.getMaterial(face.texture());
                if (material == null) {
                    continue;
                }
                MutableUsage usage = usages.computeIfAbsent(material.sprite(), ignored -> new MutableUsage());
                CuboidFace.UVs uvs = face.uvs() != null
                        ? face.uvs()
                        : defaultFaceUv(element, entry.getKey());
                TerrainUvRegion region = normalizedRegion(uvs);
                if (region == null) {
                    usage.markConservative(modelId.toString(), TerrainUsageReason.MALFORMED_UV);
                } else {
                    usage.addRegion(modelId.toString(), region);
                }
                if (material.forceTranslucent()) {
                    usage.forceTranslucent = true;
                    usage.reasons.add(TerrainUsageReason.FORCE_TRANSLUCENT);
                }
            }
        }
    }

    private static void inspectUnknownGeometry(
            Identifier modelId,
            TextureSlots slots,
            Map<Identifier, MutableUsage> usages
    ) {
        Map<String, Material> materials =
                ((TextureSlotsAccessor) (Object) slots).resourcepackunbounded$resolvedValues();
        for (Material material : new LinkedHashSet<>(materials.values())) {
            usages.computeIfAbsent(material.sprite(), ignored -> new MutableUsage())
                    .markUnknown(modelId.toString(), material.forceTranslucent());
        }
    }

    private static TerrainUvRegion normalizedRegion(CuboidFace.UVs uvs) {
        float minU = Math.min(uvs.minU(), uvs.maxU()) / 16.0F;
        float minV = Math.min(uvs.minV(), uvs.maxV()) / 16.0F;
        float maxU = Math.max(uvs.minU(), uvs.maxU()) / 16.0F;
        float maxV = Math.max(uvs.minV(), uvs.maxV()) / 16.0F;
        try {
            return new TerrainUvRegion(minU, minV, maxU, maxV);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static CuboidFace.UVs defaultFaceUv(CuboidModelElement element, Direction direction) {
        var from = element.from();
        var to = element.to();
        return switch (direction) {
            case DOWN -> new CuboidFace.UVs(from.x(), 16.0F - to.z(), to.x(), 16.0F - from.z());
            case UP -> new CuboidFace.UVs(from.x(), from.z(), to.x(), to.z());
            case NORTH -> new CuboidFace.UVs(16.0F - to.x(), 16.0F - to.y(),
                    16.0F - from.x(), 16.0F - from.y());
            case SOUTH -> new CuboidFace.UVs(from.x(), 16.0F - to.y(), to.x(), 16.0F - from.y());
            case WEST -> new CuboidFace.UVs(from.z(), 16.0F - to.y(), to.z(), 16.0F - from.y());
            case EAST -> new CuboidFace.UVs(16.0F - to.z(), 16.0F - to.y(),
                    16.0F - from.z(), 16.0F - from.y());
        };
    }

    private static TerrainSpriteUsage merge(TerrainSpriteUsage first, TerrainSpriteUsage second) {
        LinkedHashSet<String> examples = new LinkedHashSet<>(first.modelExamples());
        examples.addAll(second.modelExamples());
        LinkedHashSet<TerrainUsageReason> reasons = new LinkedHashSet<>(first.reasons());
        reasons.addAll(second.reasons());
        ArrayList<TerrainUvRegion> regions = new ArrayList<>(first.sampledRegions());
        regions.addAll(second.sampledRegions());
        return new TerrainSpriteUsage(
                first.spriteId(),
                first.requiresCanonicalTranslucentPage() || second.requiresCanonicalTranslucentPage(),
                first.fluid() || second.fluid(),
                first.forceTranslucent() || second.forceTranslucent(),
                first.wholeSpriteConservative() || second.wholeSpriteConservative(),
                first.unknownCustomGeometry() || second.unknownCustomGeometry(),
                first.referencedFaceCount() + second.referencedFaceCount(),
                examples.stream().limit(MAX_MODEL_EXAMPLES).collect(java.util.stream.Collectors.toUnmodifiableSet()),
                reasons,
                regions.stream().distinct().limit(MAX_REGIONS_PER_SPRITE).toList()
        );
    }

    private static final class MutableUsage {
        private boolean requiresCanonical;
        private boolean forceTranslucent;
        private boolean conservative;
        private boolean unknown;
        private long faceCount;
        private final Set<String> examples = new LinkedHashSet<>();
        private final Set<TerrainUsageReason> reasons = new LinkedHashSet<>();
        private final List<TerrainUvRegion> regions = new ArrayList<>();

        private void addRegion(String modelId, TerrainUvRegion region) {
            faceCount++;
            addExample(modelId);
            reasons.add(TerrainUsageReason.CUBOID_FACE_REGION);
            if (!regions.contains(region)) {
                if (regions.size() < MAX_REGIONS_PER_SPRITE) {
                    regions.add(region);
                } else {
                    conservative = true;
                    reasons.add(TerrainUsageReason.CONSERVATIVE_WHOLE_SPRITE);
                }
            }
        }

        private void markConservative(String modelId, TerrainUsageReason reason) {
            conservative = true;
            addExample(modelId);
            reasons.add(reason);
            reasons.add(TerrainUsageReason.CONSERVATIVE_WHOLE_SPRITE);
        }

        private void markUnknown(String modelId, boolean forced) {
            unknown = true;
            conservative = true;
            forceTranslucent |= forced;
            addExample(modelId);
            reasons.add(TerrainUsageReason.UNKNOWN_CUSTOM_GEOMETRY);
            reasons.add(TerrainUsageReason.CONSERVATIVE_WHOLE_SPRITE);
        }

        private void markDeclared(String modelId) {
            requiresCanonical = true;
            addExample(modelId);
            reasons.add(TerrainUsageReason.API_DECLARATION);
        }

        private void addExample(String modelId) {
            if (examples.size() < MAX_MODEL_EXAMPLES) {
                examples.add(modelId);
            }
        }

        private TerrainSpriteUsage freeze(Identifier id) {
            return new TerrainSpriteUsage(id, requiresCanonical, false, forceTranslucent,
                    conservative, unknown, faceCount, examples, reasons, regions);
        }
    }
}
