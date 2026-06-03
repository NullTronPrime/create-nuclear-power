package com.nulltronprime.createnuclearpower.client;

public class CNPRenderHooks {
    private static boolean nuclearOverride = false;

    public static boolean isNuclearOverride() {
        return nuclearOverride;
    }

    public static void setNuclearOverride(boolean value) {
        nuclearOverride = value;
    }
}
