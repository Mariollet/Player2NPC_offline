package com.goodbird.player2npc.client.util;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Environment(EnvType.CLIENT)
public final class ClientNpcStatsCache {
    private static final Map<String, StatsSnapshot> BY_TEMPLATE_ID = new ConcurrentHashMap<>();

    private ClientNpcStatsCache() {
    }

    public static StatsSnapshot get(String templateId) {
        if (templateId == null || templateId.isBlank()) {
            return null;
        }
        return BY_TEMPLATE_ID.get(templateId);
    }

    public static void put(StatsSnapshot snapshot) {
        if (snapshot == null || snapshot.templateId() == null || snapshot.templateId().isBlank()) {
            return;
        }
        BY_TEMPLATE_ID.put(snapshot.templateId(), snapshot);
    }

    public record StatsSnapshot(
            String templateId,
            boolean spawned,
            float health,
            float maxHealth,
            int armor,
            int food,
            float saturation,
            ResourceLocation dimension,
            double x,
            double y,
            double z,
            long receivedAtMs
    ) {
        public boolean isFresh(long maxAgeMs) {
            return System.currentTimeMillis() - this.receivedAtMs <= maxAgeMs;
        }
    }
}
