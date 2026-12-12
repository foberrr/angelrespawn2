package com.angelrespawn;

import net.minecraft.util.math.MathHelper;

/** Small math helpers shared by the client effects. */
public final class Fx {
    private Fx() {
    }

    public static float ease(float x) {
        x = MathHelper.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    public static float clamp01(float x) {
        return MathHelper.clamp(x, 0f, 1f);
    }

    public static int argb(float a, int rgb) {
        return ((int) (MathHelper.clamp(a, 0f, 1f) * 255f) << 24) | (rgb & 0xFFFFFF);
    }
}
