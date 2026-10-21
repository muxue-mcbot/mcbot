package com.mcbot.servercontrol.api;

/**
 * The game and loader this build of the core is for (version folder neoforge-1.21.1). Every version folder has this
 * class with the same constants; {@link McbotApi} and the hello read them, check-compat reads this file.
 */
public final class TargetPlatform {
    private TargetPlatform() {}

    public static final String MINECRAFT = "1.21.1", LOADER = "neoforge", LOADER_MIN = "21.1.217";
}
