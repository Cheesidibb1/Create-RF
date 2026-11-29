package com.createrf.chat;

import com.createrf.Config;

import java.util.Random;

/**
 * Pure game-independent maths for "how well can you hear this message?".
 * Kept free of Minecraft classes so it is trivial to test.
 */
public final class Hearing {
    /** Within this many blocks a normal message is perfectly clear. */
    public static double clearRange() { return Config.CHAT_CLEAR_RANGE.get(); }
    /** Beyond this many blocks a normal message is not heard at all. */
    public static double maxRange() { return Config.CHAT_MAX_RANGE.get(); }
    /** Shouting makes you sound this much closer (distance is multiplied by this). */
    public static final double SHOUT_DISTANCE_FACTOR = 0.5;
    /** Blur added per solid block between speaker and listener (shouting does NOT help here). */
    public static final double WALL_BLUR_PER_BLOCK = 0.35;
    /** Walls never add more than this much blur on their own. */
    public static final double WALL_BLUR_CAP = 0.8;
    /** At or above this much blur the message is simply inaudible. */
    public static final double INAUDIBLE_BLUR = 0.95;

    private Hearing() {}

    /** A message counts as shouting if it has at least 3 letters and none of them are lowercase. */
    public static boolean isShouting(String text) {
        int letters = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLowerCase(c)) {
                return false;
            }
            if (Character.isUpperCase(c)) {
                letters++;
            }
        }
        return letters >= 3;
    }

    /**
     * @param distance      blocks between speaker and listener
     * @param shouting      whether the message is in all caps
     * @param solidBlocks   number of solid (non-wool) blocks in the way
     * @return blur from 0 (crystal clear) to 1 (nothing), values &gt;= {@link #INAUDIBLE_BLUR} mean silence
     */
    public static double blur(double distance, boolean shouting, int solidBlocks) {
        double effective = shouting ? distance * SHOUT_DISTANCE_FACTOR : distance;
        double distanceBlur = clamp01((effective - clearRange()) / Math.max(1.0, maxRange() - clearRange()));
        double wallBlur = Math.min(WALL_BLUR_CAP, solidBlocks * WALL_BLUR_PER_BLOCK);
        return clamp01(distanceBlur + wallBlur);
    }

    public static boolean audible(double blur) {
        return blur < INAUDIBLE_BLUR;
    }

    /**
     * Decides which characters get blurred. Only letters and digits are ever blurred,
     * so spaces and punctuation keep the shape of the sentence.
     */
    public static boolean[] blurMask(String text, double blur, Random random) {
        boolean[] mask = new boolean[text.length()];
        for (int i = 0; i < mask.length; i++) {
            mask[i] = Character.isLetterOrDigit(text.charAt(i)) && random.nextDouble() < blur;
        }
        return mask;
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }
}
