package com.goodbird.player2npc.playerengine;

import com.goodbird.player2npc.template.NpcTemplate;
import com.player2.playerengine.PlayerEngineController;
import com.player2.playerengine.automaton.api.IBaritone;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.Objects;

public final class PlayerEngineCompat {
    private static final Logger LOGGER = LogManager.getLogger();

    private PlayerEngineCompat() {
    }

    public static PlayerEngineController createController(IBaritone baritone, NpcTemplate template, String gameId) {
        Objects.requireNonNull(baritone, "baritone");
        Objects.requireNonNull(template, "template");
        if (gameId == null) {
            gameId = "";
        }

        try {
            for (Constructor<?> ctor : PlayerEngineController.class.getConstructors()) {
                Class<?>[] p = ctor.getParameterTypes();
                if (p.length != 3) {
                    continue;
                }
                if (!p[0].isInstance(baritone)) {
                    continue;
                }

                Class<?> characterDtoClass = p[1];
                if (!characterDtoClass.isRecord()) {
                    continue;
                }
                if (p[2] != String.class) {
                    continue;
                }

                Object characterDto = createCharacterDto(characterDtoClass, template);

                return (PlayerEngineController) ctor.newInstance(baritone, characterDto, gameId);
            }

            throw new IllegalStateException("No matching PlayerEngineController ctor found");
        } catch (Exception e) {
            throw new RuntimeException("Failed to create PlayerEngineController", e);
        }
    }

    private static Object createCharacterDto(Class<?> clazz, NpcTemplate template) {
        try {
            if (!clazz.isRecord()) {
                throw new IllegalStateException("Expected record for Character DTO but got: " + clazz);
            }

            RecordComponent[] components = clazz.getRecordComponents();
            Class<?>[] paramTypes = new Class<?>[components.length];
            Object[] args = new Object[components.length];

            for (int i = 0; i < components.length; i++) {
                RecordComponent c = components[i];
                String name = c.getName();
                Class<?> type = c.getType();

                paramTypes[i] = type;
                args[i] = mapCharacterComponent(name, type, template);
            }

            Constructor<?> ctor = clazz.getDeclaredConstructor(paramTypes);
            return ctor.newInstance(args);
        } catch (Exception e) {
            LOGGER.error("Failed to construct PlayerEngine Character DTO via reflection", e);
            throw new RuntimeException(e);
        }
    }

    private static Object mapCharacterComponent(String componentName, Class<?> type, NpcTemplate template) {
        String name = componentName == null ? "" : componentName.toLowerCase();

        if (type == String.class) {
            if (name.contains("skin")) {
                return safe(template.skinUrl());
            }
            if (name.contains("short")) {
                return safe(template.shortName());
            }
            if (name.contains("desc") || name.contains("bio")) {
                return safe(template.description());
            }
            if (name.equals("id") || name.contains("name")) {
                // Favor stable id for identity; fallback to display name.
                return safe(template.id());
            }
            return "";
        }

        if (type == String[].class) {
            return new String[0];
        }

        if (type == boolean.class || type == Boolean.class) {
            return false;
        }

        if (type == int.class || type == Integer.class) {
            return 0;
        }

        if (type == long.class || type == Long.class) {
            return 0L;
        }

        // Unknown component type: best-effort null.
        return null;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
