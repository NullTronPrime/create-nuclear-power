package com.nulltronprime.createnuclearpower.client;

public class CNPRenderHooks {
    private static boolean gasOverride = false;

    public static float gasTankPressure = 0f;
    public static float gasTankMaxPressure = 12f;

    public static boolean isGasOverride() {
        return gasOverride;
    }

    public static void setGasOverride(boolean value) {
        gasOverride = value;
    }
}
