package com.teenkung.packforge.paging.internal.mc26_3.platform;

public interface ClientPlatformHooks {

    void registerClientCommands(ClientCommandDefinition commandDefinition);

    /** May only be called by an explicit user command. */
    void requestExplicitUserResourceReload();
}
