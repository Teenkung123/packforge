package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.platform.ClientCommandDefinition;
import com.teenkung.packforge.paging.internal.mc26_3.platform.ClientPlatformHooks;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class FabricClientPlatformHooks implements ClientPlatformHooks {

    @Override
    public void registerClientCommands(ClientCommandDefinition definition) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var root = ClientCommands.literal(definition.root());
            for (ClientCommandDefinition.Subcommand subcommand : definition.subcommands()) {
                var literal = ClientCommands.literal(subcommand.literal()).executes(context -> {
                    subcommand.action().accept(
                        message -> context.getSource().sendFeedback(Component.literal(message))
                    );
                    return 1;
                });
                for (ClientCommandDefinition.Subcommand.Option option : subcommand.options()) {
                    literal.then(ClientCommands.literal(option.literal()).executes(context -> {
                        option.action().accept(
                                message -> context.getSource().sendFeedback(Component.literal(message))
                        );
                        return 1;
                    }));
                }
                root.then(literal);
            }
            dispatcher.register(root);
        });
    }

    @Override
    public void requestExplicitUserResourceReload() {
        Minecraft.getInstance().reloadResourcePacks();
    }
}
