package dev.philiox.axiomaddons;

import com.moulberry.axiom.noise.FBMNoise;
import com.moulberry.axiom.noise.NoiseInterface;
import com.moulberry.axiom.noise.SimplexNoise;
import net.minecraft.client.resources.language.I18n;

/**
 * Extra noise types for Axiom's Noise Painter, appended behind Axiom's 6 noises (simplex, voronoi edges, worley,
 * metaball, white, splatter). Every noise works in unit coordinates like Axiom's own; the painter scales them and
 * turns the values into blocks through its thresholds, so only the shape of the value field matters.
 */
public final class ExtraNoises {

    public static final int AXIOM_NOISE_COUNT = 6;
    public static final String[] KEYS = {"ridged", "billow", "warped", "marble", "wood", "terraced", "cells", "waves", "plasma", "cracks"};

    private ExtraNoises() {
    }

    public static String[] appendNames(String[] names) {
        if (names.length != AXIOM_NOISE_COUNT) {
            return names;
        }
        String[] extended = new String[AXIOM_NOISE_COUNT + KEYS.length];
        System.arraycopy(names, 0, extended, 0, AXIOM_NOISE_COUNT);
        for (int i = 0; i < KEYS.length; i++) {
            extended[AXIOM_NOISE_COUNT + i] = I18n.get("philioxaxiomaddons.noise." + KEYS[i]);
        }
        return extended;
    }

    public static boolean isExtra(int type) {
        return type >= AXIOM_NOISE_COUNT && type < AXIOM_NOISE_COUNT + KEYS.length;
    }

    /** The noise for an extra type, layered into octaves like Axiom does for its simplex noise. */
    public static NoiseInterface create(int type, int seed, int octaves, float lacunarity, float gain) {
        int index = type - AXIOM_NOISE_COUNT;
        if (octaves <= 1) {
            return single(index, seed);
        }
        NoiseInterface[] layers = new NoiseInterface[octaves];
        for (int i = 0; i < octaves; i++) {
            layers[i] = single(index, seed + i);
        }
        return new FBMNoise(lacunarity, gain, layers);
    }

    private static NoiseInterface single(int index, int seed) {
        // Axiom's simplex gives 0..1, the fields below work with -1..1
        NoiseInterface a = signed(new SimplexNoise(seed));
        NoiseInterface b = signed(new SimplexNoise(seed + 1013));
        NoiseInterface c = signed(new SimplexNoise(seed + 2027));
        return switch (index) {
            // Sharp ridges like mountain crests
            case 0 -> of((x, y, z) -> 1 - 2 * Math.abs(a.evaluate(x, y, z)), (x, y) -> 1 - 2 * Math.abs(a.evaluate(x, y)));
            // Soft round lumps like clouds
            case 1 -> of((x, y, z) -> 2 * Math.abs(a.evaluate(x, y, z)) - 1, (x, y) -> 2 * Math.abs(a.evaluate(x, y)) - 1);
            // Simplex pushed around by two other noises: swirly, flowing shapes
            case 2 -> of((x, y, z) -> a.evaluate(x + 1.5 * b.evaluate(x, y, z), y + 1.5 * c.evaluate(x, y, z), z + 1.5 * b.evaluate(z, x, y)),
                (x, y) -> a.evaluate(x + 1.5 * b.evaluate(x, y), y + 1.5 * c.evaluate(x, y)));
            // Veins of marble: stripes bent by noise
            case 3 -> of((x, y, z) -> (float) Math.sin((x + y * 0.3 + 2.5 * fbm(b, x, y, z)) * Math.PI),
                (x, y) -> (float) Math.sin((x + 2.5 * fbm2(b, x, y)) * Math.PI));
            // Growth rings of a tree trunk
            case 4 -> of((x, y, z) -> rings(Math.sqrt(x * x + z * z) + 0.4 * b.evaluate(x, y * 0.2, z)),
                (x, y) -> rings(Math.sqrt(x * x + y * y) + 0.4 * b.evaluate(x, y)));
            // Flat steps like terraced fields or contour lines
            case 5 -> of((x, y, z) -> steps(a.evaluate(x, y, z)), (x, y) -> steps(a.evaluate(x, y)));
            // Blocky cells, each one flat with its own value
            case 6 -> of((x, y, z) -> cell((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z), seed),
                (x, y) -> cell((int) Math.floor(x), (int) Math.floor(y), 0, seed));
            // Parallel waves, slightly wobbling
            case 7 -> of((x, y, z) -> (float) Math.sin((x + 0.35 * b.evaluate(x, y, z)) * Math.PI * 2),
                (x, y) -> (float) Math.sin((x + 0.35 * b.evaluate(x, y)) * Math.PI * 2));
            // Overlapping sine waves like a lava lamp
            case 8 -> of((x, y, z) -> (float) ((Math.sin(x * 2.1) + Math.sin(y * 1.7 + z) + Math.sin((x + z) * 1.3) + Math.sin(Math.sqrt(x * x + y * y + z * z) * 2)) / 4 * 0.75
                    + 0.25 * a.evaluate(x, y, z)),
                (x, y) -> (float) ((Math.sin(x * 2.1) + Math.sin(y * 1.7) + Math.sin((x + y) * 1.3) + Math.sin(Math.sqrt(x * x + y * y) * 2)) / 4 * 0.75
                    + 0.25 * a.evaluate(x, y)));
            // Thin cracks where the noise crosses zero
            default -> of((x, y, z) -> crack(a.evaluate(x, y, z), b.evaluate(x * 2, y * 2, z * 2)),
                (x, y) -> crack(a.evaluate(x, y), b.evaluate(x * 2, y * 2)));
        };
    }

    private static float fbm(NoiseInterface noise, double x, double y, double z) {
        return noise.evaluate(x, y, z) * 0.6f + noise.evaluate(x * 2.1, y * 2.1, z * 2.1) * 0.3f + noise.evaluate(x * 4.3, y * 4.3, z * 4.3) * 0.1f;
    }

    private static float fbm2(NoiseInterface noise, double x, double y) {
        return noise.evaluate(x, y) * 0.6f + noise.evaluate(x * 2.1, y * 2.1) * 0.3f + noise.evaluate(x * 4.3, y * 4.3) * 0.1f;
    }

    private static float rings(double r) {
        double f = r * 3 - Math.floor(r * 3);
        return (float) (f * 2 - 1);
    }

    private static float steps(float value) {
        return (float) (Math.floor((value + 1) * 3) / 3 - 1);
    }

    private static float cell(int x, int y, int z, int seed) {
        int h = x * 0x27d4eb2d ^ y * 0x165667b1 ^ z * 0x9e3779b1 ^ seed * 0x85ebca6b;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        return (h & 0xFFFF) / 32767.5f - 1;
    }

    private static float crack(float value, float detail) {
        float width = 0.06f + 0.03f * detail;
        return Math.abs(value) < width ? 1 : -1 + Math.abs(value) * 0.3f;
    }

    @FunctionalInterface
    private interface Field3 {
        float at(double x, double y, double z);
    }

    @FunctionalInterface
    private interface Field2 {
        float at(double x, double y);
    }

    private static NoiseInterface signed(NoiseInterface noise) {
        return new NoiseInterface() {
            @Override
            public float evaluate(double x, double y) {
                return noise.evaluate(x, y) * 2 - 1;
            }

            @Override
            public float evaluate(double x, double y, double z) {
                return noise.evaluate(x, y, z) * 2 - 1;
            }
        };
    }

    /** Turns a -1..1 field into the 0..1 range of Axiom's noises. */
    private static NoiseInterface of(Field3 three, Field2 two) {
        return new NoiseInterface() {
            @Override
            public float evaluate(double x, double y) {
                return Math.clamp((two.at(x, y) + 1) / 2, 0f, 1f);
            }

            @Override
            public float evaluate(double x, double y, double z) {
                return Math.clamp((three.at(x, y, z) + 1) / 2, 0f, 1f);
            }
        };
    }
}
