package com.goodbird.player2npc.template;

import net.minecraft.resources.ResourceLocation;

/**
 * Template local décrivant un NPC sélectionnable.
 */
public record NpcTemplate(
        String id,
        String name,
        String shortName,
        String description,
        String skinUrl,
        ResourceLocation defaultTexture
) {
    public NpcTemplate {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id is blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is blank");
        }
        if (shortName == null || shortName.isBlank()) {
            shortName = name;
        }
        if (description == null) {
            description = "";
        }
        if (skinUrl == null) {
            skinUrl = "";
        }
    }
}
