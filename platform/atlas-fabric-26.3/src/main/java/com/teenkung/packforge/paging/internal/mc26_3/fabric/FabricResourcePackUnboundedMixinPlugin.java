package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilityState;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.MixinActivationPlan;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.MixinActivationRules;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;
import com.teenkung.packforge.paging.internal.mc26_3.config.ResourcePackUnboundedConfigManager;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.LoggerFactory;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class FabricResourcePackUnboundedMixinPlugin implements IMixinConfigPlugin {

    private static final Set<String> RENDERER_REPLACEMENTS = Set.of(
        "canvas",
        "nvidium",
        "vulkanmod",
        "voxy"
    );
    private MixinActivationPlan plan;

    @Override
    public void onLoad(String mixinPackage) {
        if (!PackForgePagingGate.enabled()) return;
        var existing = EarlyCompatibilityState.snapshot();
        if (existing.isPresent()) {
            plan = existing.orElseThrow().activationPlan();
            return;
        }
        FabricPlatformEnvironment environment = new FabricPlatformEnvironment();
        Map<String, String> versions = environment.loadedModVersions();
        boolean unknownRenderer = RENDERER_REPLACEMENTS.stream().anyMatch(versions::containsKey);
        ModCompatibilityState state = new ModCompatibilityState(
            versions,
            environment.isDevelopmentEnvironment(),
            unknownRenderer
        );
        var config = ResourcePackUnboundedConfigManager.load();
        plan = MixinActivationRules.constrain(MixinActivationRules.evaluate(state), state, config);
        EarlyCompatibilityState.publish(new EarlyCompatibilitySnapshot(
            versions,
            state.developmentEnvironment(),
            unknownRenderer,
            plan
        ));
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return plan != null && plan.shouldApply(mixinClassName);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(
        String targetClassName,
        ClassNode targetClass,
        String mixinClassName,
        IMixinInfo mixinInfo
    ) {
    }

    @Override
    public void postApply(
        String targetClassName,
        ClassNode targetClass,
        String mixinClassName,
        IMixinInfo mixinInfo
    ) {
    }
}
