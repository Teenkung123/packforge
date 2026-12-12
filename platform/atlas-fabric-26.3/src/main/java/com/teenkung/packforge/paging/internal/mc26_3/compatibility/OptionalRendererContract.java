package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.io.IOException;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;

/** Binary contracts for the Minecraft 26.3 optional renderer hooks. */
final class OptionalRendererContract {

    private static final String SODIUM = "net/caffeinemc/mods/sodium/";
    private static final String CHUNK = SODIUM + "client/render/chunk/";
    private static final String PASS = CHUNK + "terrain/TerrainRenderPass";
    private static final String PASSES = CHUNK + "terrain/DefaultTerrainRenderPasses";
    private static final String MATERIAL = CHUNK + "terrain/material/Material";
    private static final String BUFFERS = CHUNK + "compile/ChunkBuildBuffers";
    private static final String BUILDER = CHUNK + "compile/buffers/ChunkModelBuilder";
    private static final String OUTPUT = CHUNK + "compile/ChunkBuildOutput";
    private static final String MESH = CHUNK + "data/BuiltSectionMeshParts";
    private static final String FOG = SODIUM + "client/util/FogParameters";
    private static final String MATRICES = CHUNK + "ChunkRenderMatrices";
    private static final String PIPELINE = "com/mojang/renderpearl/api/pipeline/RenderPipeline";
    private static final String SAMPLER = "com/mojang/renderpearl/api/textures/GpuSampler";
    private static final String TEXTURE_VIEW = "com/mojang/renderpearl/api/textures/GpuTextureView";
    private static final String PASS_ARRAY = "[" + object(PASS);
    private static final String PASS_BUILDER = "(" + object(PASS) + ")" + object(BUILDER);
    private static final String MATERIAL_BUILDER = "(" + object(MATERIAL) + ")" + object(BUILDER);
    private static final int INSTANCE = Opcodes.ACC_STATIC;
    private static final int OVERRIDABLE = Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_PRIVATE;

    private OptionalRendererContract() {
    }

    static void verifySodium(ClassFileContract contract) throws IOException {
        verifyChunkRouting(contract);
        verifyBuildAndRegionStorage(contract);
        verifyDrawLifecycle(contract);
    }

    static void verifyIris(ClassFileContract contract) throws IOException {
        String irisPipeline = "net/irisshaders/iris/pipeline/IrisRenderingPipeline";
        String shaderKey = "net/irisshaders/iris/pipeline/programs/ShaderKey";
        String pipelines = "net/irisshaders/iris/pipeline/IrisPipelines";
        MethodNode classifier = contract.method(pipelines, "getPipeline",
            "(" + object(irisPipeline) + object(PIPELINE) + ")" + object(shaderKey),
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
        contract.invocation(classifier, Opcodes.INVOKEVIRTUAL, PIPELINE, "getLocation",
            "()" + object("net/minecraft/resources/Identifier"));
        contract.invocation(classifier, Opcodes.INVOKEVIRTUAL, PIPELINE, "getShaderDefines",
            "()" + object("net/minecraft/client/renderer/ShaderDefines"));

        MethodNode pbrHook = contract.method("net/irisshaders/iris/mixin/MixinGlRenderPass",
            "iris$bind", "(Ljava/lang/String;" + object(TEXTURE_VIEW) + object(SAMPLER)
                + object("org/spongepowered/asm/mixin/injection/callback/CallbackInfo") + ")V",
            0, Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
        contract.invocation(pbrHook, Opcodes.INVOKEVIRTUAL, irisPipeline, "onSetAlbedoTex",
            "(" + object(TEXTURE_VIEW) + ")V");
        contract.field("net/irisshaders/iris/compat/sodium/mixin/MixinDefaultChunkRenderer",
            "shouldDrawShadow", "[Z", 0, Opcodes.ACC_STATIC);
    }

    private static void verifyChunkRouting(ClassFileContract contract) throws IOException {
        String vertexType = CHUNK + "vertex/format/ChunkVertexType";
        String renderData = CHUNK + "data/BuiltSectionInfo$Builder";
        contract.field(BUFFERS, "builders",
            "Lit/unimi/dsi/fastutil/objects/Reference2ReferenceOpenHashMap;", 0, INSTANCE);
        contract.field(BUFFERS, "vertexType", object(vertexType), 0, INSTANCE);
        contract.target(BUFFERS, "init", "(" + object(renderData) + "I)V");
        contract.target(BUFFERS, "get", MATERIAL_BUILDER);
        contract.target(BUFFERS, "get", PASS_BUILDER);
        contract.target(BUFFERS, "createMesh", "(" + object(PASS) + "IZZ)" + object(MESH));

        String baked = CHUNK + "compile/buffers/BakedChunkModelBuilder";
        String vertexBuffer = CHUNK + "vertex/builder/ChunkMeshBufferBuilder";
        contract.method(baked, "<init>", "([" + object(vertexBuffer) + ")V",
            Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(baked, "begin", "(" + object(renderData) + "I)V",
            Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(vertexBuffer, "<init>", "(" + object(vertexType) + "I)V",
            Opcodes.ACC_PUBLIC, INSTANCE);

        String blockRenderer = CHUNK + "compile/pipeline/BlockRenderer";
        contract.field(blockRenderer, "buffers", object(BUFFERS), 0, INSTANCE);
        MethodNode bufferQuad = contract.target(blockRenderer, "bufferQuad",
            "(" + object(SODIUM + "client/render/model/MutableQuadViewImpl") + "[F"
                + object(MATERIAL) + ")V");
        var builderCalls = contract.invocation(bufferQuad, Opcodes.INVOKEVIRTUAL,
            BUFFERS, "get", PASS_BUILDER);
        contract.uniqueLocal(blockRenderer, bufferQuad, builderCalls,
            object("net/minecraft/client/renderer/texture/TextureAtlasSprite"));

        String fluid = SODIUM + "fabric/render/FluidRendererImpl";
        contract.field(fluid, "fluidStates",
            object("net/minecraft/client/renderer/block/FluidStateModelSet"), 0, INSTANCE);
        contract.target(fluid, "render", "(" + object(SODIUM + "client/world/LevelSlice")
            + object("net/minecraft/world/level/block/state/BlockState")
            + object("net/minecraft/world/level/material/FluidState")
            + object("net/minecraft/core/BlockPos") + object("net/minecraft/core/BlockPos")
            + object(CHUNK + "translucent_sorting/TranslucentGeometryCollector")
            + object(BUFFERS) + ")V");
    }

    private static void verifyBuildAndRegionStorage(ClassFileContract contract) throws IOException {
        String task = CHUNK + "compile/tasks/ChunkBuilderMeshingTask";
        MethodNode execute = contract.target(task, "execute",
            "(" + object(CHUNK + "compile/ChunkBuildContext")
                + object(SODIUM + "client/util/task/CancellationToken") + ")" + object(OUTPUT));
        var finishAnchors = contract.fieldRead(execute, Opcodes.GETSTATIC,
            PASSES, "ALL", PASS_ARRAY);
        contract.uniqueLocal(task, execute, finishAnchors, object(BUFFERS));
        contract.field(OUTPUT, "meshes", "Ljava/util/Map;", Opcodes.ACC_PUBLIC, INSTANCE);
        contract.field(OUTPUT, "translucentData",
            object(CHUNK + "translucent_sorting/data/TranslucentData"), Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(OUTPUT, "getMesh", "(" + object(PASS) + ")" + object(MESH),
            Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(MESH, "computeVertexCounts", "()[I", Opcodes.ACC_PUBLIC, INSTANCE);
        String translucent = CHUNK + "translucent_sorting/data/PresentTranslucentData";
        contract.method(translucent, "getInputQuadCount", "()I", Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(translucent, "getIndexQuadCount", "()I", Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(CHUNK + "translucent_sorting/data/TranslucentData", "meshesWereModified",
            "()Z", Opcodes.ACC_PUBLIC, INSTANCE);
        String sortBehavior = CHUNK + "translucent_sorting/SortBehavior";
        contract.field(task, "sortBehavior", object(sortBehavior), 0, INSTANCE);
        contract.field(sortBehavior, "OFF", object(sortBehavior), Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, 0);

        String regions = CHUNK + "region/RenderRegionManager";
        String uniforms = object(CHUNK + "UniformBufferManager");
        contract.target(regions, "uploadResults", "(Ljava/util/Collection;" + uniforms + ")V");
        MethodNode uploadRegion = contract.target(regions, "uploadResults",
            "(" + object(CHUNK + "region/RenderRegion") + "Ljava/util/Collection;" + uniforms + ")V");
        contract.fieldRead(uploadRegion, Opcodes.GETSTATIC, PASSES, "ALL", PASS_ARRAY);

        MethodNode relocate = contract.target(CHUNK + "region/RenderRegion",
            "onGeometrySegmentChange", "(I)V");
        contract.fieldRead(relocate, Opcodes.GETSTATIC, PASSES, "ALL", PASS_ARRAY);
    }

    private static void verifyDrawLifecycle(ClassFileContract contract) throws IOException {
        String renderer = SODIUM + "client/render/SodiumWorldRenderer";
        String group = "net/minecraft/client/renderer/chunk/ChunkSectionLayerGroup";
        String renderPass = "com/mojang/renderpearl/api/commands/RenderPass";
        String oitStage = "net/minecraft/client/renderer/oit/OitStage";
        contract.field(renderer, "lastFogParameters", object(FOG), 0, INSTANCE);
        contract.target(renderer, "reload", "()V");
        contract.target(renderer, "setupTerrain", "(Lnet/minecraft/client/Camera;"
            + object(SODIUM + "client/render/viewport/Viewport") + object(FOG)
            + "ZZLorg/joml/Matrix4f;)V");
        contract.target(renderer, "drawChunkLayer",
            "(" + object(renderPass) + object(group) + object(MATRICES) + "DDD"
                + object(SAMPLER) + object(oitStage) + ")V");
        contract.target(renderer, "renderLayer",
            "(" + object(MATRICES) + object(PASS) + "DDD" + object(FOG) + object(SAMPLER)
                + object(renderPass) + object(oitStage) + ")V");

        contract.classAccess(PASS, Opcodes.ACC_PUBLIC, Opcodes.ACC_FINAL | Opcodes.ACC_INTERFACE);
        contract.method(PASS, "<init>", "(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;ZZ)V",
            Opcodes.ACC_PUBLIC, INSTANCE);
        contract.method(PASS, "isTranslucent", "()Z", Opcodes.ACC_PUBLIC, OVERRIDABLE);
        contract.method(PASS, "supportsFragmentDiscard", "()Z", Opcodes.ACC_PUBLIC, OVERRIDABLE);
        contract.method(PASS, "getPipeline", "()" + object(PIPELINE), Opcodes.ACC_PUBLIC, OVERRIDABLE);
        contract.method(PASS, "getAtlas", "()" + object(TEXTURE_VIEW), Opcodes.ACC_PUBLIC, OVERRIDABLE);
        contract.field(PASSES, "ALL", PASS_ARRAY, Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, 0);

        String shaderRenderer = CHUNK + "ShaderChunkRenderer";
        contract.target(shaderRenderer, "compileProgram",
            "(" + object(PASS) + object(oitStage) + ")" + object(PIPELINE));
        contract.target(shaderRenderer, "begin",
            "(" + object(PASS) + object(FOG) + object(SAMPLER) + object(oitStage) + ")V");
        String defaultRenderer = CHUNK + "DefaultChunkRenderer";
        contract.field(defaultRenderer, "shouldDraw", "[Z", 0, INSTANCE);
        contract.method(defaultRenderer, "<init>",
            "(" + object(CHUNK + "vertex/format/ChunkVertexType") + ")V",
            Opcodes.ACC_PUBLIC, INSTANCE);
        MethodNode prepare = contract.target(defaultRenderer, "prepare",
            "(" + object(CHUNK + "lists/ChunkRenderListIterable")
                + object(SODIUM + "client/render/viewport/CameraTransform") + "Z)V");
        contract.fieldRead(prepare, Opcodes.GETSTATIC, PASSES, "ALL", PASS_ARRAY);
        MethodNode draw = contract.target(defaultRenderer, "render",
            "(" + object(MATRICES) + object(CHUNK + "lists/ChunkRenderListIterable")
                + object(PASS) + object(SODIUM + "client/render/viewport/CameraTransform")
                + object(FOG) + "Z" + object(renderPass) + object(SAMPLER)
                + object("com/mojang/renderpearl/api/buffers/GpuBufferSlice")
                + object("com/mojang/renderpearl/api/buffers/GpuBuffer") + object(oitStage) + ")V");
        contract.invocation(draw, Opcodes.INVOKESTATIC, PASSES, "getPassIndex",
            "(" + object(PASS) + ")I");
        contract.invocation(draw, Opcodes.INVOKEVIRTUAL, PASS, "getAtlas",
            "()" + object(TEXTURE_VIEW));
    }

    private static String object(String owner) {
        return "L" + owner + ";";
    }
}
