package local.killeffect;

import java.nio.ByteBuffer;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

final class ShahedNoiseAtlas {
    static final int TILE = 64;
    static final int TILE_WITH_BORDER = 66;
    static final int COLUMNS = 8;
    static final int SIZE = 528;
    private static CompletableFuture<ByteBuffer> data;

    private ShahedNoiseAtlas() {
    }

    static synchronized CompletableFuture<ByteBuffer> data() {
        if (data == null) {
            data = CompletableFuture.supplyAsync(ShahedNoiseAtlas::generate);
        }
        return data;
    }

    private static ByteBuffer generate() {
        byte[] volume = Voxels.DATA;
        ByteBuffer atlas = ByteBuffer.allocateDirect(557568);
        for (int z = 0; z < 64; ++z) {
            int tileX = z % 8 * 66;
            int tileY = z / 8 * 66;
            for (int y = 0; y < 66; ++y) {
                int sy = Math.floorMod(y - 1, 64);
                for (int x = 0; x < 66; ++x) {
                    int sx = Math.floorMod(x - 1, 64);
                    int offset = ((tileY + y) * 528 + tileX + x) * 2;
                    int source = ((z * 64 + sy) * 64 + sx) * 2;
                    atlas.put(offset, volume[source]);
                    atlas.put(offset + 1, volume[source + 1]);
                }
            }
        }
        atlas.position(0);
        return atlas;
    }

    static double sample(double x, double y, double z, int channel) {
        double px = (x - Math.floor(x)) * 64.0 - 0.5;
        double py = (y - Math.floor(y)) * 64.0 - 0.5;
        double pz = (z - Math.floor(z)) * 64.0 - 0.5;
        int ix = (int)Math.floor(px);
        int iy = (int)Math.floor(py);
        int iz = (int)Math.floor(pz);
        double fx = px - (double)ix;
        double fy = py - (double)iy;
        double fz = pz - (double)iz;
        double value = 0.0;
        for (int corner = 0; corner < 8; ++corner) {
            int dx = corner & 1;
            int dy = corner >> 1 & 1;
            int dz = corner >> 2;
            int index = (((iz + dz & 0x3F) * 64 + (iy + dy & 0x3F)) * 64 + (ix + dx & 0x3F)) * 2;
            value += (double)(Voxels.DATA[index + channel] & 0xFF) / 255.0 * (dx == 0 ? 1.0 - fx : fx) * (dy == 0 ? 1.0 - fy : fy) * (dz == 0 ? 1.0 - fz : fz);
        }
        return value;
    }

    static byte[] generateVolume() {
        Random random = new Random(1337L);
        float[] perlin = new float[262144];
        float[] worley = new float[perlin.length];
        float amplitude = 0.5f;
        for (int frequency : new int[]{4, 8, 16, 32}) {
            ShahedNoiseAtlas.addPerlin(perlin, frequency, amplitude, random);
            amplitude *= 0.5f;
        }
        ShahedNoiseAtlas.addWorley(worley, 4, 0.625f, random);
        ShahedNoiseAtlas.addWorley(worley, 8, 0.25f, random);
        ShahedNoiseAtlas.addWorley(worley, 16, 0.125f, random);
        float min = Float.MAX_VALUE;
        float max = -3.4028235E38f;
        for (float value : perlin) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        byte[] result = new byte[perlin.length * 2];
        for (int i = 0; i < perlin.length; ++i) {
            result[2 * i] = (byte)Math.round((perlin[i] - min) / (max - min) * 255.0f);
            result[2 * i + 1] = (byte)Math.round(Math.max(0.0f, Math.min(1.0f, worley[i])) * 255.0f);
        }
        return result;
    }

    private static void addPerlin(float[] out, int frequency, float amplitude, Random random) {
        float[] gradients = new float[frequency * frequency * frequency * 3];
        for (int i = 0; i < gradients.length; i += 3) {
            float z;
            float y;
            float x;
            float squared;
            while ((squared = (x = random.nextFloat() * 2.0f - 1.0f) * x + (y = random.nextFloat() * 2.0f - 1.0f) * y + (z = random.nextFloat() * 2.0f - 1.0f) * z) > 1.0f || squared < 0.001f) {
            }
            float length = (float)Math.sqrt(squared);
            gradients[i] = x / length;
            gradients[i + 1] = y / length;
            gradients[i + 2] = z / length;
        }
        float cellSize = 64.0f / (float)frequency;
        for (int z = 0; z < 64; ++z) {
            for (int y = 0; y < 64; ++y) {
                for (int x = 0; x < 64; ++x) {
                    int index;
                    float px = (float)x / cellSize;
                    float py = (float)y / cellSize;
                    float pz = (float)z / cellSize;
                    int ix = (int)px;
                    int iy = (int)py;
                    int iz = (int)pz;
                    float fx = px - (float)ix;
                    float fy = py - (float)iy;
                    float fz = pz - (float)iz;
                    float value = 0.0f;
                    for (int corner = 0; corner < 8; ++corner) {
                        int dx = corner & 1;
                        int dy = corner >> 1 & 1;
                        int dz = corner >> 2;
                        int index2 = (((iz + dz) % frequency * frequency + (iy + dy) % frequency) * frequency + (ix + dx) % frequency) * 3;
                        float dot = gradients[index2] * (fx - (float)dx) + gradients[index2 + 1] * (fy - (float)dy) + gradients[index2 + 2] * (fz - (float)dz);
                        dot *= ShahedNoiseAtlas.fade(dx == 1 ? fx : 1.0f - fx);
                        dot *= ShahedNoiseAtlas.fade(dy == 1 ? fy : 1.0f - fy);
                        value += (dot *= ShahedNoiseAtlas.fade(dz == 1 ? fz : 1.0f - fz));
                    }
                    int n = index = (z * 64 + y) * 64 + x;
                    out[n] = out[n] + value * amplitude;
                }
            }
        }
    }

    private static void addWorley(float[] out, int frequency, float amplitude, Random random) {
        float[] points = new float[frequency * frequency * frequency * 3];
        for (int i = 0; i < points.length; ++i) {
            points[i] = random.nextFloat();
        }
        float cellSize = 64.0f / (float)frequency;
        for (int z = 0; z < 64; ++z) {
            for (int y = 0; y < 64; ++y) {
                for (int x = 0; x < 64; ++x) {
                    float px = ((float)x + 0.5f) / cellSize;
                    float py = ((float)y + 0.5f) / cellSize;
                    float pz = ((float)z + 0.5f) / cellSize;
                    float squared = Float.MAX_VALUE;
                    for (int dz = -1; dz <= 1; ++dz) {
                        for (int dy = -1; dy <= 1; ++dy) {
                            for (int dx = -1; dx <= 1; ++dx) {
                                int cx = (int)px + dx;
                                int cy = (int)py + dy;
                                int cz = (int)pz + dz;
                                int index = ((Math.floorMod(cz, frequency) * frequency + Math.floorMod(cy, frequency)) * frequency + Math.floorMod(cx, frequency)) * 3;
                                float ax = (float)cx + points[index] - px;
                                float ay = (float)cy + points[index + 1] - py;
                                float az = (float)cz + points[index + 2] - pz;
                                squared = Math.min(squared, ax * ax + ay * ay + az * az);
                            }
                        }
                    }
                    int n = (z * 64 + y) * 64 + x;
                    out[n] = out[n] + (1.0f - Math.min(1.0f, (float)Math.sqrt(squared))) * amplitude;
                }
            }
        }
    }

    private static float fade(float t) {
        return t * t * t * (t * (t * 6.0f - 15.0f) + 10.0f);
    }

    private static final class Voxels {
        static final byte[] DATA = ShahedNoiseAtlas.generateVolume();

        private Voxels() {
        }
    }
}

