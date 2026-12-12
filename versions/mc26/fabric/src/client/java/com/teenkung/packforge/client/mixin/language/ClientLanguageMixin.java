package com.teenkung.packforge.client.mixin.language;

import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
	// Loader alone does not mount mod resources. Preserve pack overrides and
	// fill in the bundled English labels before Minecraft freezes its map.
	@ModifyArg(method = "loadFrom", at = @At(value = "INVOKE",
		target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"), index = 0)
	private static Map<String, String> packforge$includeLabels(Map<String, String> translations) {
		try (var stream = ClientLanguage.class.getResourceAsStream("/assets/packforge/lang/en_us.json")) {
			if (stream != null) Language.loadFromJson(stream, translations::putIfAbsent);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return translations;
	}
}
