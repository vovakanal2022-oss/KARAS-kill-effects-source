package local.killeffect;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class Port26Client
implements ClientModInitializer {
    /** SDL scancodes, as used by the key mapping constructor in this game version. */
    private static final int KEY_J = 13;
    private static final int KEY_K = 14;
    private static final long WATCH_NANOS = 30000000000L;
    private static boolean wasDead;
    private static KeyMapping preview;
    private static KeyMapping menu;
    private static final Map<LivingEntity, Long> watched = new LinkedHashMap<LivingEntity, Long>();

    public void onInitializeClient() {
        KarasConfig.load();
        KillEffectRenderer.register();
        KeyMapping.Category category = KeyMapping.Category.register((Identifier)Identifier.fromNamespaceAndPath((String)Karas.ID, (String)"effects"));
        preview = KeyMappingHelper.registerKeyMapping((KeyMapping)new KeyMapping("key.karas_kill_effects.preview", KEY_K, category));
        menu = KeyMappingHelper.registerKeyMapping((KeyMapping)new KeyMapping("key.karas_kill_effects.menu", KEY_J, category));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft client = Minecraft.getInstance();
            if (KarasConfig.enabled && player == client.player && entity instanceof LivingEntity living && living != player && living.isAlive() && (KarasConfig.targets == 0 || living instanceof Player)) {
                watched.put(living, System.nanoTime());
                if (watched.size() > 128) {
                    watched.remove(watched.keySet().iterator().next());
                }
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                KarasScreen.open(null);
            }
            while (preview.consumeClick()) {
                Port26Client.preview(client);
            }
            if (client.player == null || client.level == null) {
                watched.clear();
                KillEffectRenderer.clearShahed();
                return;
            }
            long now = System.nanoTime();
            KillEffectRenderer.tickShahed();
            boolean dead = ((LivingEntity)client.player).isDeadOrDying();
            if (dead && !wasDead && KarasConfig.enabled && KarasConfig.ownDeath) {
                KillEffectRenderer.trigger(client.level, (LivingEntity)client.player, KarasConfig.pickKind());
            }
            wasDead = dead;
            if (!watched.isEmpty()) {
                Iterator<Map.Entry<LivingEntity, Long>> iterator = watched.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry<LivingEntity, Long> entry = iterator.next();
                    LivingEntity target = entry.getKey();
                    long attackedAt = entry.getValue();
                    if (target.isDeadOrDying() || target.isRemoved()) {
                        if (now - attackedAt < WATCH_NANOS && KarasConfig.enabled) {
                            KillEffectRenderer.trigger(client.level, target, KarasConfig.pickKind());
                        }
                        iterator.remove();
                        continue;
                    }
                    if (now - attackedAt < WATCH_NANOS) continue;
                    iterator.remove();
                }
            }
            for (ShahedVisual active : KillEffectRenderer.activeShaheds()) {
                ShahedAudio.tick(client.level, active, now);
            }
        });
    }

    /** Plays the currently selected effect on the player (preview key and the menu's test button). */
    static void preview(Minecraft client) {
        if (client.level == null || client.player == null) {
            return;
        }
        KillEffectRenderer.trigger(client.level, (LivingEntity)client.player, KarasConfig.pickKind());
    }
}
