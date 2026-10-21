package com.mcbot.servercontrol.api;

/**
 * The game and loader this build of the core is for (version folder forge-1.20.1). Every version folder has this
 * class with the same constants; {@link McbotApi} and the hello read them.
 */
public final class TargetPlatform {
    private TargetPlatform() {}

    public static final String MINECRAFT = "1.20.1", LOADER = "forge", LOADER_MIN = "47.3.33";
}
