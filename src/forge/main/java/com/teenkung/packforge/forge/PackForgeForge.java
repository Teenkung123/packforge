package com.teenkung.packforge.forge;

import com.teenkung.packforge.PackForge;
import com.teenkung.packforge.PackForgeCore;
import com.teenkung.packforge.client.PackForgeClient;
import com.teenkung.packforge.client.config.PackForgeConfigScreen;
import com.teenkung.packforge.platform.PackForgeServices;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
//? if >=26.4.1 {
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
//? }

@Mod(PackForge.MOD_ID)
public final class PackForgeForge {
	//? if >=26.4.1 {
	public PackForgeForge(FMLJavaModLoadingContext context) {
		init(context);
	}
	//? }
	//? if <26.4.1 {
	public PackForgeForge() {
		init(ModLoadingContext.get());
	}
	//? }

	private static void init(ModLoadingContext context) {
		PackForgeServices.init(new ForgePackForgePlatform());
		PackForgeCore.init();
		PackForgeClient.initClient();
		context.registerExtensionPoint(
			ConfigScreenHandler.ConfigScreenFactory.class,
			() -> new ConfigScreenHandler.ConfigScreenFactory(
				(ignored, parent) -> new PackForgeConfigScreen(parent)
			)
		);
	}
}
