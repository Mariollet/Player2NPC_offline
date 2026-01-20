package com.goodbird.player2npc.commands;

import com.goodbird.player2npc.companion.AutomatoneEntity;
import com.goodbird.player2npc.companion.CompanionManager;
import com.goodbird.player2npc.template.NpcTemplateRegistry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import dev.architectury.event.events.common.CommandRegistrationEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class NpcCommands {
    private static final Logger LOGGER = LogManager.getLogger();
    
    private NpcCommands() {
    }

    private static final SuggestionProvider<CommandSourceStack> TEMPLATE_ID_SUGGESTIONS = (ctx, builder) -> {
        List<String> ids = NpcTemplateRegistry.all().stream().map(t -> t.id()).toList();
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private static CompletableFuture<Suggestions> suggestPlayerEngineCommands(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            String id = StringArgumentType.getString(ctx, "id");
            AutomatoneEntity companion = CompanionManager.get(player).getActiveCompanion(id).orElse(null);
            if (companion != null && companion.controller != null) {
                var names = companion.controller.getCommandExecutor().allCommands().stream()
                        .map(c -> c.getName() == null ? "" : c.getName())
                        .filter(s -> s != null && !s.isBlank())
                        .toList();
                return SharedSuggestionProvider.suggest(names, builder);
            }
        } catch (Exception ignored) {
        }
        return SharedSuggestionProvider.suggest(List.of("follow", "idle", "stop", "goto", "get"), builder);
    }

    private static CompletableFuture<Suggestions> suggestItemIds(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        try {
            var reg = ctx.getSource().getServer().registryAccess().registryOrThrow(Registries.ITEM);
            String prefix = builder.getRemainingLowerCase();
            Set<String> suggestions = new LinkedHashSet<>();
            for (ResourceLocation key : reg.keySet()) {
                String full = key.toString();
                String path = key.getPath();
                if (prefix.isEmpty() || full.toLowerCase().startsWith(prefix) || path.toLowerCase().startsWith(prefix)) {
                    // Prefer vanilla short form too (minecraft namespace only).
                    if ("minecraft".equals(key.getNamespace())) {
                        suggestions.add(path);
                    }
                    suggestions.add(full);
                }
            }
            return SharedSuggestionProvider.suggest(suggestions, builder);
        } catch (Exception ignored) {
            return SharedSuggestionProvider.suggest(List.of("minecraft:oak_log", "oak_log"), builder);
        }
    }

    private static CompletableFuture<Suggestions> suggestPeRunArgs(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        String commandName;
        try {
            commandName = StringArgumentType.getString(ctx, "command");
        } catch (Exception e) {
            commandName = "";
        }
        if (commandName == null) {
            commandName = "";
        }
        String c = commandName.trim().toLowerCase();
        if (!"get".equals(c)) {
            return builder.buildFuture();
        }

        // Best-effort: suggest item ids for first arg, then counts.
        String remaining = builder.getRemainingLowerCase();
        boolean endsWithSpace = remaining.endsWith(" ");
        String[] parts = remaining.trim().isEmpty() ? new String[0] : remaining.trim().split("\\s+");
        int argIndex = parts.length;
        if (endsWithSpace) {
            argIndex += 1;
        }

        // Arg 1 (item)
        if (argIndex <= 1) {
            return suggestItemIds(ctx, builder);
        }

        // Arg 2 (count)
        String last = endsWithSpace ? "" : (parts.length == 0 ? "" : parts[parts.length - 1]);
        List<String> counts = List.of("1", "4", "8", "10", "16", "32", "64");
        if (last.isEmpty()) {
            return SharedSuggestionProvider.suggest(counts, builder);
        }
        String prefix = builder.getRemainingLowerCase();
        // builder.getRemainingLowerCase() includes the whole args string; suggesting raw numbers still works at the end.
        return SharedSuggestionProvider.suggest(counts.stream().filter(n -> n.startsWith(last)).toList(), builder);
    }

    public static void register() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registryAccess, environment) -> {
            register(dispatcher);
        });
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("npc")
                .then(Commands.literal("list").executes(ctx -> {
                    String ids = String.join(", ", NpcTemplateRegistry.all().stream().map(t -> t.id()).toList());
                    ctx.getSource().sendSuccess(() -> Component.literal("Templates: " + ids), false);
                    return 1;
                }))
                .then(Commands.literal("summon")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(TEMPLATE_ID_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "id");
                                    CompanionManager.get(player).ensureCompanionExists(id);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Summoned: " + id), false);
                                    return 1;
                                })))
                // Despawn command removed - companions are now fully persistent entities in the world
                .then(Commands.literal("follow")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(TEMPLATE_ID_SUGGESTIONS)
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String id = StringArgumentType.getString(ctx, "id");

                    LOGGER.info("[NpcCommands] /npc follow {} requested by player {}", id, player.getName().getString());
                    AutomatoneEntity companion = CompanionManager.get(player)
                            .getActiveCompanion(id)
                            .orElse(null);
                    if (companion == null) {
                        LOGGER.warn("[NpcCommands] /npc follow {} failed: companion not found", id);
                        ctx.getSource().sendFailure(
                                Component.literal("No active companion '" + id + "'. Use /npc summon " + id));
                        return 0;
                    }

                    if (companion.controller == null) {
                        // On-demand controller creation (avoid creating during world load)
                        if (!companion.ensureController(player)) {
                            LOGGER.warn("[NpcCommands] /npc follow {} failed: could not create controller on-demand (entity id={}, templateId={})",
                                    id, companion.getId(), companion.templateId);
                            ctx.getSource().sendFailure(Component.literal(
                                    "Companion controller not ready yet. Try again in a second."));
                            return 0;
                        }
                    }

                    try {
                        LOGGER.info("[NpcCommands] /npc follow {}: Setting owner and executing command (controller owner before: {})", 
                                id, companion.controller.getOwner() != null ? companion.controller.getOwner().getName().getString() : "null");
                        companion.controller.setOwner(player);
                        companion.executeCommand("follow");
                        LOGGER.info("[NpcCommands] /npc follow {}: Command executed successfully", id);
                        ctx.getSource().sendSuccess(() -> Component.literal("Following: " + id), false);
                        return 1;
                    } catch (Exception e) {
                        LOGGER.error("[NpcCommands] /npc follow {} failed with exception", id, e);
                        ctx.getSource().sendFailure(Component.literal(
                                "Follow failed: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
                        return 0;
                    }
                })))
                .then(Commands.literal("wait")
                        .then(Commands.argument("id", StringArgumentType.word())
                        .suggests(TEMPLATE_ID_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "id");

                                    AutomatoneEntity companion = CompanionManager.get(player)
                                            .getActiveCompanion(id)
                                            .orElse(null);
                                    if (companion == null) {
                                        ctx.getSource().sendFailure(
                                                Component.literal("No active companion '" + id + "'. Use /npc summon " + id));
                                        return 0;
                                    }

                                    if (companion.controller == null) {
                                        if (!companion.ensureController(player)) {
                                            ctx.getSource().sendFailure(Component.literal(
                                                    "Companion controller not ready yet. Try again in a second."));
                                            return 0;
                                        }
                                    }

                                    try {
                                        companion.controller.setOwner(player);
                                        companion.controller.cancelUserTask();
                                        companion.controller.stop();
                                        // Persist mode so reset-on-load auto-respawn restores "wait"
                                        companion.setPersistentMode("wait");
                                        ctx.getSource().sendSuccess(() -> Component.literal("Waiting: " + id), false);
                                        return 1;
                                    } catch (Exception e) {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "Wait failed: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
                                        return 0;
                                    }
                                })))
                .then(Commands.literal("pe")
                        .executes(ctx -> {
                            for (Component line : PlayerEngineCommandHelper.generalHelpLines()) {
                                ctx.getSource().sendSuccess(() -> line, false);
                            }
                            return 1;
                        })
                        .then(Commands.literal("list")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(TEMPLATE_ID_SUGGESTIONS)
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            String id = StringArgumentType.getString(ctx, "id");
                                            AutomatoneEntity companion = CompanionManager.get(player)
                                                    .getActiveCompanion(id)
                                                    .orElse(null);
                                            if (companion == null || companion.controller == null) {
                                                ctx.getSource().sendFailure(Component.literal(
                                                        "No active companion/controller for '" + id + "'."));
                                                return 0;
                                            }
                                            try {
                                                var executor = companion.controller.getCommandExecutor();
                                                var names = executor.allCommands().stream()
                                                        .map(c -> c.getName() == null ? "" : c.getName())
                                                        .filter(s -> s != null && !s.isBlank())
                                                        .toList();

                                                ctx.getSource().sendSuccess(() -> Component.literal("PlayerEngine commands (" + names.size() + "):"), false);
                                                List<String> chunk = new ArrayList<>(10);
                                                for (String n : names) {
                                                    chunk.add(n);
                                                    if (chunk.size() >= 10) {
                                                        String line = String.join(", ", chunk);
                                                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                                                        chunk.clear();
                                                    }
                                                }
                                                if (!chunk.isEmpty()) {
                                                    String line = String.join(", ", chunk);
                                                    ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                                                }
                                                return 1;
                                            } catch (Exception e) {
                                                ctx.getSource().sendFailure(Component.literal(
                                                        "Failed to list commands: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
                                                return 0;
                                            }
                                        })))
                        .then(Commands.literal("help")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(TEMPLATE_ID_SUGGESTIONS)
                                        .executes(ctx -> {
                                            for (Component line : PlayerEngineCommandHelper.generalHelpLines()) {
                                                ctx.getSource().sendSuccess(() -> line, false);
                                            }
                                            return 1;
                                        })
                                        .then(Commands.argument("command", StringArgumentType.word())
                                                .suggests(NpcCommands::suggestPlayerEngineCommands)
                                                .executes(ctx -> {
                                                    return peArgsOrTemplate(ctx, StringArgumentType.getString(ctx, "command"), false);
                                                }))))
                        .then(Commands.literal("args")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(TEMPLATE_ID_SUGGESTIONS)
                                        .then(Commands.argument("command", StringArgumentType.word())
                                                .suggests(NpcCommands::suggestPlayerEngineCommands)
                                                .executes(ctx -> peArgsOrTemplate(ctx, StringArgumentType.getString(ctx, "command"), true)))))
                        .then(Commands.literal("run")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(TEMPLATE_ID_SUGGESTIONS)
                                        .then(Commands.argument("command", StringArgumentType.word())
                                                .suggests(NpcCommands::suggestPlayerEngineCommands)
                                                .executes(ctx -> runPlayerEngineCommand(ctx, StringArgumentType.getString(ctx, "command"), ""))
                                                .then(Commands.argument("args", StringArgumentType.greedyString())
                                        .suggests(NpcCommands::suggestPeRunArgs)
                                                        .executes(ctx -> runPlayerEngineCommand(ctx,
                                                                StringArgumentType.getString(ctx, "command"),
                                                                StringArgumentType.getString(ctx, "args"))))))))
                        .then(Commands.literal("get")
                            .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(TEMPLATE_ID_SUGGESTIONS)
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                    .suggests(NpcCommands::suggestItemIds)
                                    .executes(ctx -> {
                                        ResourceLocation item = ResourceLocationArgument.getId(ctx, "item");
                                        return runPlayerEngineCommand(ctx, "get", item + " 1");
                                    })
                                    .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            ResourceLocation item = ResourceLocationArgument.getId(ctx, "item");
                                            int count = IntegerArgumentType.getInteger(ctx, "count");
                                            return runPlayerEngineCommand(ctx, "get", item + " " + count);
                                        })))))
                        .then(Commands.literal("goto")
                            .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(TEMPLATE_ID_SUGGESTIONS)
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                    .then(Commands.argument("y", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> {
                                                int x = IntegerArgumentType.getInteger(ctx, "x");
                                                int y = IntegerArgumentType.getInteger(ctx, "y");
                                                int z = IntegerArgumentType.getInteger(ctx, "z");
                                                return runPlayerEngineCommand(ctx, "goto", x + " " + y + " " + z);
                                            }))))))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(
                            () -> Component.literal("/npc list | /npc summon <id> | /npc follow <id> | /npc wait <id> | /npc pe ..."),
                            false);
                    return 1;
                });

        dispatcher.register(root);
    }

    private static int peArgsOrTemplate(CommandContext<CommandSourceStack> ctx, String commandName, boolean allowFallback) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            String id = StringArgumentType.getString(ctx, "id");
            AutomatoneEntity companion = CompanionManager.get(player).getActiveCompanion(id).orElse(null);
            if (companion == null || companion.controller == null) {
                if (!allowFallback) {
                    for (Component line : PlayerEngineCommandHelper.commandHelpLines(commandName)) {
                        ctx.getSource().sendSuccess(() -> line, false);
                    }
                    return 1;
                }
                ctx.getSource().sendFailure(Component.literal("No active companion/controller for '" + id + "'."));
                return 0;
            }

            var executor = companion.controller.getCommandExecutor();
            Object cmdObj = null;
            String wanted = commandName == null ? "" : commandName.trim().toLowerCase();
            for (var c : executor.allCommands()) {
                String n = c.getName() == null ? "" : c.getName().trim().toLowerCase();
                if (!wanted.isEmpty() && wanted.equals(n)) {
                    cmdObj = c;
                    break;
                }
            }

            List<Component> lines = PlayerEngineCommandHelper.runtimeArgsLines(cmdObj, commandName);
            for (Component line : lines) {
                ctx.getSource().sendSuccess(() -> line, false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Args lookup failed: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
            return 0;
        }
    }

    private static int runPlayerEngineCommand(CommandContext<CommandSourceStack> ctx, String commandName, String args) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            String id = StringArgumentType.getString(ctx, "id");

            AutomatoneEntity companion = CompanionManager.get(player).getActiveCompanion(id).orElse(null);
            if (companion == null) {
                ctx.getSource().sendFailure(Component.literal("No active companion '" + id + "'. Use /npc summon " + id));
                return 0;
            }
            if (companion.controller == null) {
                ctx.getSource().sendFailure(Component.literal("Companion has no controller (offline-safe). Can't run commands."));
                return 0;
            }

            String full = (commandName == null ? "" : commandName.trim());
            if (args != null && !args.isBlank()) {
                full = full + " " + args.trim();
            }
            if (full.isBlank()) {
                ctx.getSource().sendFailure(Component.literal("Empty command."));
                return 0;
            }

            final String fullCommand = full;

            companion.controller.setOwner(player);
            var executor = companion.controller.getCommandExecutor();
            executor.executeWithPrefix(fullCommand);
            ctx.getSource().sendSuccess(() -> Component.literal("Ran on " + id + ": " + fullCommand), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Command failed: " + e.getClass().getSimpleName() + ": " + e.getMessage()));
            return 0;
        }
    }
}
