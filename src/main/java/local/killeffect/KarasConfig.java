package local.killeffect;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.loader.api.FabricLoader;

/** User settings, stored in config/karas-kill-effects.properties. */
public final class KarasConfig {
    /** Effect choice: the ordinal of a {@link StrikeKind}, or this value for a random pick. */
    public static final int EFFECT_RANDOM = StrikeKind.values().length;
    /** Volumetric fire ray-march density per preset; 1.0 is the original look. */
    public static final float[] QUALITY_STEPS = new float[]{0.42f, 0.6f, 0.8f, 1.0f};
    /** Quality index that adapts the fire detail to the current frame rate. */
    public static final int QUALITY_AUTO = 4;
    /** Quality index that skips the volumetric fire pass completely. */
    public static final int QUALITY_OFF = 5;

    public static volatile boolean enabled = true;
    public static volatile int effect = 0;
    /** 0 = any living target, 1 = players only. */
    public static volatile int targets = 0;
    /** 0 = low .. 3 = ultra (original), 4 = automatic. */
    public static volatile int quality = QUALITY_AUTO;
    /** Blast size in percent of the effect's own size. */
    public static volatile int blastSize = 100;
    public static volatile int volumeApproach = 100;
    public static volatile int volumeBlast = 100;
    public static volatile boolean ownDeath = false;
    public static volatile boolean poolShahed = true;
    public static volatile boolean poolBallistic = true;
    public static volatile boolean poolFpv = true;
    public static volatile boolean poolKaras = true;
    public static volatile boolean poolShark = true;
    public static volatile boolean poolVan = true;
    public static volatile int maxEffects = 6;
    public static volatile int volume = 100;
    public static volatile int renderDistance = 160;
    public static volatile boolean groundScorch = true;
    public static volatile boolean debris = true;
    public static volatile boolean smoke = true;
    public static volatile boolean victimReplay = true;
    public static volatile boolean debrisSounds = true;

    private KarasConfig() {
    }

    public static StrikeKind pickKind() {
        StrikeKind[] kinds = StrikeKind.values();
        int choice = effect;
        if (choice < 0 || choice >= kinds.length) {
            boolean[] pool = new boolean[]{poolShahed, poolBallistic, poolFpv, poolKaras, poolShark, poolVan};
            int enabledCount = 0;
            for (boolean inPool : pool) {
                enabledCount += inPool ? 1 : 0;
            }
            if (enabledCount == 0) {
                return kinds[ThreadLocalRandom.current().nextInt(kinds.length)];
            }
            int pick = ThreadLocalRandom.current().nextInt(enabledCount);
            for (int i = 0; i < kinds.length; ++i) {
                if (pool[i] && pick-- == 0) {
                    return kinds[i];
                }
            }
            return kinds[0];
        }
        return kinds[choice];
    }

    public static float fireQuality() {
        int level = quality;
        if (level == QUALITY_OFF) {
            return 0.0f;
        }
        if (level == QUALITY_AUTO) {
            return KillEffectRenderer.autoDetail();
        }
        return QUALITY_STEPS[Math.clamp(level, 0, QUALITY_STEPS.length - 1)];
    }

    public static double blastFactor() {
        int size = blastSize;
        return size == 100 ? 1.0 : (double)Math.clamp(size, 50, 200) / 100.0;
    }

    /** Presets: 0 = weak PC, 1 = balanced, 2 = maximum beauty. */
    public static void applyPreset(int preset) {
        switch (preset) {
            case 0 -> {
                quality = QUALITY_OFF;
                maxEffects = 2;
                renderDistance = 96;
                smoke = false;
                debris = true;
                groundScorch = false;
                victimReplay = false;
            }
            case 1 -> {
                quality = QUALITY_AUTO;
                maxEffects = 4;
                renderDistance = 160;
                smoke = true;
                debris = true;
                groundScorch = true;
                victimReplay = true;
            }
            default -> {
                quality = 3;
                maxEffects = 8;
                renderDistance = 256;
                smoke = true;
                debris = true;
                groundScorch = true;
                victimReplay = true;
            }
        }
    }

    public static float volumeGain() {
        return (float)Math.clamp(volume, 0, 100) / 100.0f;
    }

    private static String effectKey() {
        StrikeKind[] kinds = StrikeKind.values();
        int choice = effect;
        return choice >= 0 && choice < kinds.length ? kinds[choice].key : "random";
    }

    /** Reads the effect by name; older files stored a number where 3 meant random. */
    private static int effectFromKey(String key, int legacy) {
        if (key == null) {
            return legacy == 3 ? EFFECT_RANDOM : legacy;
        }
        for (StrikeKind kind : StrikeKind.values()) {
            if (kind.key.equals(key.trim())) {
                return kind.ordinal();
            }
        }
        return EFFECT_RANDOM;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("karas-kill-effects.properties");
    }

    public static void load() {
        try {
            Path file = KarasConfig.file();
            if (!Files.isRegularFile(file)) {
                return;
            }
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            }
            enabled = KarasConfig.bool(p, "enabled", enabled);
            effect = KarasConfig.effectFromKey(p.getProperty("effectKind"), KarasConfig.number(p, "effect", effect, 0, 3));
            poolKaras = KarasConfig.bool(p, "poolKaras", poolKaras);
            poolShark = KarasConfig.bool(p, "poolShark", poolShark);
            poolVan = KarasConfig.bool(p, "poolVan", poolVan);
            targets = KarasConfig.number(p, "targets", targets, 0, 1);
            quality = KarasConfig.number(p, "quality", quality, 0, 5);
            blastSize = KarasConfig.number(p, "blastSize", blastSize, 50, 200);
            volumeApproach = KarasConfig.number(p, "volumeApproach", volumeApproach, 0, 100);
            volumeBlast = KarasConfig.number(p, "volumeBlast", volumeBlast, 0, 100);
            ownDeath = KarasConfig.bool(p, "ownDeath", ownDeath);
            poolShahed = KarasConfig.bool(p, "poolShahed", poolShahed);
            poolBallistic = KarasConfig.bool(p, "poolBallistic", poolBallistic);
            poolFpv = KarasConfig.bool(p, "poolFpv", poolFpv);
            maxEffects = KarasConfig.number(p, "maxEffects", maxEffects, 1, 16);
            volume = KarasConfig.number(p, "volume", volume, 0, 100);
            renderDistance = KarasConfig.number(p, "renderDistance", renderDistance, 32, 256);
            groundScorch = KarasConfig.bool(p, "groundScorch", groundScorch);
            debris = KarasConfig.bool(p, "debris", debris);
            smoke = KarasConfig.bool(p, "smoke", smoke);
            victimReplay = KarasConfig.bool(p, "victimReplay", victimReplay);
            debrisSounds = KarasConfig.bool(p, "debrisSounds", debrisSounds);
        } catch (Exception ignored) {
            // a broken config file must never stop the game: keep the defaults
        }
    }

    public static void save() {
        try {
            Properties p = new Properties();
            p.setProperty("enabled", Boolean.toString(enabled));
            p.setProperty("effectKind", KarasConfig.effectKey());
            p.setProperty("poolKaras", Boolean.toString(poolKaras));
            p.setProperty("poolShark", Boolean.toString(poolShark));
            p.setProperty("poolVan", Boolean.toString(poolVan));
            p.setProperty("targets", Integer.toString(targets));
            p.setProperty("quality", Integer.toString(quality));
            p.setProperty("blastSize", Integer.toString(blastSize));
            p.setProperty("volumeApproach", Integer.toString(volumeApproach));
            p.setProperty("volumeBlast", Integer.toString(volumeBlast));
            p.setProperty("ownDeath", Boolean.toString(ownDeath));
            p.setProperty("poolShahed", Boolean.toString(poolShahed));
            p.setProperty("poolBallistic", Boolean.toString(poolBallistic));
            p.setProperty("poolFpv", Boolean.toString(poolFpv));
            p.setProperty("maxEffects", Integer.toString(maxEffects));
            p.setProperty("volume", Integer.toString(volume));
            p.setProperty("renderDistance", Integer.toString(renderDistance));
            p.setProperty("groundScorch", Boolean.toString(groundScorch));
            p.setProperty("debris", Boolean.toString(debris));
            p.setProperty("smoke", Boolean.toString(smoke));
            p.setProperty("victimReplay", Boolean.toString(victimReplay));
            p.setProperty("debrisSounds", Boolean.toString(debrisSounds));
            Path file = KarasConfig.file();
            Files.createDirectories(file.getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                p.store(out, "KARAS-kill-effects");
            }
        } catch (Exception ignored) {
            // settings simply stay in memory for this session
        }
    }

    public static void reset() {
        enabled = true;
        effect = 0;
        targets = 0;
        quality = QUALITY_AUTO;
        blastSize = 100;
        volumeApproach = 100;
        volumeBlast = 100;
        ownDeath = false;
        poolShahed = true;
        poolBallistic = true;
        poolFpv = true;
        poolKaras = true;
        poolShark = true;
        poolVan = true;
        maxEffects = 6;
        volume = 100;
        renderDistance = 160;
        groundScorch = true;
        debris = true;
        smoke = true;
        victimReplay = true;
        debrisSounds = true;
    }

    private static boolean bool(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static int number(Properties p, String key, int fallback, int min, int max) {
        try {
            return Math.clamp(Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim()), min, max);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}
