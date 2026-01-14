package com.goodbird.player2npc.template;

import java.util.List;
import com.goodbird.player2npc.Player2NPC;
import net.minecraft.resources.ResourceLocation;

public final class DefaultNpcTemplates {
    private DefaultNpcTemplates() {
    }

    public static List<NpcTemplate> all() {
        return List.of(defaultCompanion());
    }

    public static NpcTemplate defaultCompanion() {
        return new NpcTemplate(
                "budy",
                "Budy",
                "Budy",
                "Local companion",
                "",
                ResourceLocation.fromNamespaceAndPath(Player2NPC.MOD_ID, "textures/skins/budy.png")
        );
    }
}
