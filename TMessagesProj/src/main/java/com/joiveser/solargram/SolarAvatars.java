package com.joiveser.solargram;

/** How round the avatars are: from a circle to a square. */
public final class SolarAvatars {

    static final int[] PERCENTS = {100, 75, 50, 25, 0};

    private static final String KEY = "avatarCornersPercent";

    private static volatile int percent = -1;

    private SolarAvatars() {
    }

    static int percent() {
        int current = percent;
        if (current < 0) {
            try {
                current = Math.max(0, Math.min(100, Integer.parseInt(SolarConfig.getText(KEY))));
            } catch (NumberFormatException e) {
                current = 100;
            }
            percent = current;
        }
        return current;
    }

    static void setPercent(int value) {
        percent = value;
        SolarConfig.setText(KEY, Integer.toString(value));
    }

    public static boolean isRound() {
        return percent() == 100;
    }

    /** The corner radius to use instead of {@code circleRadius}, which makes a full circle. Never zero: zero means a circle to AvatarDrawable. */
    public static int radius(float circleRadius) {
        return isRound() ? (int) circleRadius : Math.max(1, Math.round(circleRadius * percent() / 100f));
    }
}
