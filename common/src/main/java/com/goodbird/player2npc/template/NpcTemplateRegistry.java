package com.goodbird.player2npc.template;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registre simple de templates disponibles côté client et serveur.
 *
 * Pour l'instant: une liste hardcodée via {@link DefaultNpcTemplates}.
 */
public final class NpcTemplateRegistry {
    private static final Map<String, NpcTemplate> BY_ID = new LinkedHashMap<>();

    static {
        for (NpcTemplate template : DefaultNpcTemplates.all()) {
            BY_ID.put(template.id(), template);
        }
    }

    private NpcTemplateRegistry() {
    }

    public static List<NpcTemplate> all() {
        return List.copyOf(BY_ID.values());
    }

    public static NpcTemplate getOrDefault(String id) {
        if (id == null) return DefaultNpcTemplates.defaultCompanion();
        return BY_ID.getOrDefault(id, DefaultNpcTemplates.defaultCompanion());
    }
}
