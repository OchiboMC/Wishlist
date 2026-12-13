package net.ochibo.wishlist.client.ui.independent;

/** Original curves baked once at at most 120 samples/second per keyframe segment. */
final class AddToWishlistMotion {
    private static final int BAKE_FPS = 120;
    static final long DURATION_MS = 550L;

    private static final float[][] MOTION_KEYS = {
            { 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f },
            { 57.0f, 0.0f, -12.12038f, 1.15f, 10.0f, 1.0f },
            { 130.0f, 0.0f, -22.1059f, 1.0f, -5.0f, 1.0f },
            { 387.0f, 0.0f, -31.24768f, 1.0f, 5.0f, 1.0f },
            { 477.0f, 0.0f, -31.75808f, 1.5f, -10.0f, 1.0f },
            { 550.0f, 0.0f, -32.0f, 0.0f, 0.0f, 1.0f }
    };

    private static final float[][][] MOTION_CURVES = {
            { // 0ms -> 57ms
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.42f, 0.0f, 0.58f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f }
            },
            { // 57ms -> 130ms
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.42f, 0.0f, 0.58f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f }
            },
            { // 130ms -> 387ms
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f }
            },
            { // 387ms -> 477ms
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f }
            },
            { // 477ms -> 550ms
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f },
                    { 0.0f, 0.0f, 0.22f, 1.0f }
            }
    };


    // Each interval stores four Hermite coefficients per animated property.
    // Baking values and tangents preserves the original keyframes and avoids
    // both Bezier inversion and temporary arrays during rendering.
    private static final float[][][] BAKED = bake();

    private AddToWishlistMotion() {}

    static void sample(long age, float[] output) {
        if (age <= 0) {
            System.arraycopy(MOTION_KEYS[0], 1, output, 0, 5);
            return;
        }
        if (age >= DURATION_MS) {
            System.arraycopy(MOTION_KEYS[MOTION_KEYS.length - 1], 1, output, 0, 5);
            return;
        }
        int segment = 0;
        while (age > MOTION_KEYS[segment + 1][0]) segment++;
        float[] start = MOTION_KEYS[segment];
        float[] end = MOTION_KEYS[segment + 1];
        if (age == end[0]) {
            System.arraycopy(end, 1, output, 0, 5);
            return;
        }
        float frame = (age - start[0]) * BAKED[segment].length / (end[0] - start[0]);
        int index = Math.min((int) frame, BAKED[segment].length - 1);
        float f = frame - index;
        float[] coefficients = BAKED[segment][index];
        for (int p = 0; p < 5; p++) {
            int c = p * 4;
            output[p] = ((coefficients[c + 3] * f + coefficients[c + 2]) * f
                    + coefficients[c + 1]) * f + coefficients[c];
        }
    }

    private static float[][][] bake() {
        float[][][] result = new float[MOTION_KEYS.length - 1][][];
        for (int segment = 0; segment < result.length; segment++) {
            float[] start = MOTION_KEYS[segment];
            float[] end = MOTION_KEYS[segment + 1];
            // Round down to keep every interval at least 1/120 second long.
            int intervals = Math.max(1, (int) ((end[0] - start[0]) * BAKE_FPS / 1000));
            result[segment] = new float[intervals][20];
            float[][] samples = new float[intervals + 1][10];
            for (int frame = 0; frame <= intervals; frame++) {
                float f = (float) frame / intervals;
                for (int p = 0; p < 5; p++) {
                    float[] curve = MOTION_CURVES[segment][p];
                    float u = bezierParameter(f, curve);
                    float value = f <= 0 ? 0 : f >= 1 ? 1 : bezierAxis(u, curve[1], curve[3]);
                    float slope = f <= 0 && curve[0] == 0
                            ? curve[3] / curve[2]
                            : bezierDerivative(u, curve[1], curve[3]) / bezierDerivative(u, curve[0], curve[2]);
                    float delta = end[p + 1] - start[p + 1];
                    samples[frame][p * 2] = start[p + 1] + delta * value;
                    samples[frame][p * 2 + 1] = delta * slope / intervals;
                }
            }
            for (int frame = 0; frame < intervals; frame++) {
                for (int p = 0; p < 5; p++) {
                    float v0 = samples[frame][p * 2], v1 = samples[frame + 1][p * 2];
                    float m0 = samples[frame][p * 2 + 1], m1 = samples[frame + 1][p * 2 + 1];
                    float[] coefficients = result[segment][frame];
                    int c = p * 4;
                    coefficients[c] = v0;
                    coefficients[c + 1] = m0;
                    coefficients[c + 2] = 3 * (v1 - v0) - 2 * m0 - m1;
                    coefficients[c + 3] = 2 * (v0 - v1) + m0 + m1;
                }
            }
        }
        return result;
    }

    private static float bezierParameter(float f, float[] curve) {
        if (f <= 0) return 0;
        if (f >= 1) return 1;
        float low = 0, high = 1;
        for (int i = 0; i < 25; i++) {
            float mid = (low + high) * 0.5f;
            if (bezierAxis(mid, curve[0], curve[2]) < f) low = mid;
            else high = mid;
        }
        return (low + high) * 0.5f;
    }

    private static float bezierAxis(float u, float p1, float p2) {
        float v = 1 - u;
        return 3 * v * v * u * p1 + 3 * v * u * u * p2 + u * u * u;
    }

    private static float bezierDerivative(float u, float p1, float p2) {
        float v = 1 - u;
        return 3 * v * v * p1 + 6 * v * u * (p2 - p1) + 3 * u * u * (1 - p2);
    }
}
