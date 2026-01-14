package com.goodbird.player2npc.commands;

import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class PlayerEngineCommandHelper {
    private PlayerEngineCommandHelper() {
    }

    public static List<Component> generalHelpLines() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("PlayerEngine helper:"));
        lines.add(Component.literal("- Use /npc pe list <id> to show available commands"));
        lines.add(Component.literal("- Use /npc pe run <id> <command> [args...] (TAB completes command name)"));
        lines.add(Component.literal("- Use /npc pe args <id> <command> to show arguments/usage (best effort)"));
        lines.add(Component.literal("- Use /npc pe help <id> <command> for argument templates"));
        lines.add(Component.literal("Common placeholders: <id> <item_id> <count> <x> <y> <z>"));
        lines.add(Component.literal("Examples: /npc pe run default get minecraft:oak_log 10"));
        lines.add(Component.literal("          /npc pe run default goto 100 70 -20"));
        return lines;
    }

    public static List<Component> runtimeArgsLines(Object commandObject, String commandName) {
        List<Component> lines = new ArrayList<>();
        String c = commandName == null ? "" : commandName.trim().toLowerCase();
        lines.add(Component.literal("PlayerEngine args: " + (c.isEmpty() ? "<unknown>" : c)));

        if (commandObject == null) {
            lines.add(Component.literal("No command object available (can't introspect)."));
            lines.addAll(commandHelpLines(commandName));
            return lines;
        }

        String usage = firstNonBlank(
                invokeString(commandObject, "getUsage"),
                invokeString(commandObject, "usage"),
                invokeString(commandObject, "getSyntax"),
                invokeString(commandObject, "syntax")
        );
        if (usage != null && !usage.isBlank()) {
            lines.add(Component.literal("Usage: " + usage));
        }

        String description = firstNonBlank(
                invokeString(commandObject, "getDescription"),
                invokeString(commandObject, "description"),
                invokeString(commandObject, "getHelp"),
                invokeString(commandObject, "help")
        );
        if (description != null && !description.isBlank()) {
            lines.add(Component.literal(description));
        }

        Object argsObj = firstNonNull(
                invokeAny(commandObject, "getArgs"),
                invokeAny(commandObject, "getArguments"),
                invokeAny(commandObject, "args"),
                invokeAny(commandObject, "arguments"),
                readField(commandObject, "args"),
                readField(commandObject, "arguments"),
                readField(commandObject, "params"),
                readField(commandObject, "parameters")
        );

        List<String> argStrings = toStringList(argsObj);
        if (!argStrings.isEmpty()) {
            lines.add(Component.literal("Args:"));
            for (String s : argStrings) {
                lines.add(Component.literal("- " + s));
            }
        } else if (usage == null || usage.isBlank()) {
            lines.add(Component.literal("(No args metadata found. Showing templates/fallback.)"));
            lines.addAll(commandHelpLines(commandName));
        }

        return lines;
    }

    public static List<Component> commandHelpLines(String commandName) {
        String c = commandName == null ? "" : commandName.trim().toLowerCase();
        List<Component> lines = new ArrayList<>();

        if (c.isEmpty()) {
            return generalHelpLines();
        }

        lines.add(Component.literal("PlayerEngine command help: " + c));
        switch (c) {
            case "get" -> {
                lines.add(Component.literal("Usage: get <item_id> <count>"));
                lines.add(Component.literal("Example: get minecraft:oak_log 10"));
            }
            case "goto" -> {
                lines.add(Component.literal("Usage: goto <x> <y> <z>"));
                lines.add(Component.literal("Example: goto 100 70 -20"));
            }
            case "follow" -> lines.add(Component.literal("Usage: follow"));
            case "stop" -> lines.add(Component.literal("Usage: stop"));
            case "idle" -> lines.add(Component.literal("Usage: idle"));
            case "attack" -> {
                lines.add(Component.literal("Usage: attack <target>"));
                lines.add(Component.literal("Example: attack zombie"));
            }
            case "deposit" -> lines.add(Component.literal("Usage: deposit (varies by build/settings)"));
            case "scan" -> lines.add(Component.literal("Usage: scan (arguments vary by build/settings)"));
            case "locate_structure" -> {
                lines.add(Component.literal("Usage: locate_structure <structure_id>"));
                lines.add(Component.literal("Example: locate_structure minecraft:village"));
            }
            case "build_structure" -> {
                lines.add(Component.literal("Usage: build_structure <name> (arguments vary by build/settings)"));
            }
            case "farm" -> {
                lines.add(Component.literal("Usage: farm <item_id> <count> (if supported)"));
                lines.add(Component.literal("Example: farm minecraft:wheat 64"));
            }
            default -> lines.add(Component.literal("No template for this command. Use /npc pe list <id> and try /npc pe run <id> " + c + " ..."));
        }

        return lines;
    }

    private static String invokeString(Object target, String methodName) {
        Object v = invokeAny(target, methodName);
        if (v instanceof String s) {
            return s;
        }
        return null;
    }

    private static Object invokeAny(Object target, String methodName) {
        if (target == null || methodName == null || methodName.isBlank()) {
            return null;
        }
        try {
            Method m = target.getClass().getMethod(methodName);
            if (m.getParameterCount() != 0) {
                return null;
            }
            m.setAccessible(true);
            return m.invoke(target);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Object readField(Object target, String fieldName) {
        if (target == null || fieldName == null || fieldName.isBlank()) {
            return null;
        }
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            return f.get(target);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Object firstNonNull(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static List<String> toStringList(Object value) {
        List<String> out = new ArrayList<>();
        if (value == null) {
            return out;
        }
        if (value instanceof String s) {
            if (!s.isBlank()) {
                out.add(s);
            }
            return out;
        }
        if (value instanceof Collection<?> c) {
            for (Object o : c) {
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
            return out;
        }
        if (value.getClass().isArray()) {
            int len = java.lang.reflect.Array.getLength(value);
            for (int i = 0; i < len; i++) {
                Object o = java.lang.reflect.Array.get(value, i);
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
            return out;
        }

        out.add(String.valueOf(value));
        return out;
    }
}
