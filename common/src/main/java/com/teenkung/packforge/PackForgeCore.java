package com.teenkung.packforge;

import com.teenkung.packforge.config.FeatureFlags;
import com.teenkung.packforge.config.OptimizationPlan;
import com.teenkung.packforge.config.PackForgeCapabilities;
import com.teenkung.packforge.config.PackForgeConfig;
import com.teenkung.packforge.platform.PackForgeServices;

public final class PackForgeCore {
	public static void init() {
		PackForgeServices.platform().logPlatformInfo();
		var codeSource = PackForgeCore.class.getProtectionDomain().getCodeSource();
		PackForge.LOGGER.info("PackForge runtime source: {}", codeSource == null ? "unknown" : codeSource.getLocation());
		PackForgeConfig.load();
		OptimizationPlan plan = OptimizationPlan.capture(PackForgeConfig.get());
		plan.decisions().forEach((stage, decision) -> {
			if (decision.requested() && !decision.effective()) {
				PackForge.LOGGER.info("PackForge stage {}: requested=true effective=false owner={} reason={}",
					stage, decision.owner(), decision.reason());
			}
		});
		PackForge.LOGGER.info("PackForge capabilities: target={} available={} unavailable={}",
			PackForgeCapabilities.target(), PackForgeCapabilities.available(), PackForgeCapabilities.unavailable());
		if (!PackForgeCapabilities.unknownIdentifiers().isEmpty()) {
			PackForge.LOGGER.warn("PackForge capability profile contains unknown identifiers: {}", PackForgeCapabilities.unknownIdentifiers());
		}
		PackForge.LOGGER.info("PackForge initialized (loader={}, loaderIndex={}, atlasCap={}, atlasRetry={})",
			PackForgeServices.platform().loaderName(),
			FeatureFlags.loaderIndexEnabled(),
			FeatureFlags.atlasCapEnabled(),
			FeatureFlags.atlasRetryEnabled());
	}

	private PackForgeCore() {}
}
