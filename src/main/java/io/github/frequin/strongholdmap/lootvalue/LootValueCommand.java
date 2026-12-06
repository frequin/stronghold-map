package io.github.frequin.strongholdmap.lootvalue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;

/** {@code /lootvalue audit|export [namespace]} (op level 2). Raw, untranslated output. */
public final class LootValueCommand {

	/** Export folder, under the world folder. */
	static final String EXPORT_FOLDER = "stronghold_map/loot_value_export";

	private LootValueCommand() {
	}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("lootvalue")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("audit")
						.executes(ctx -> audit(ctx.getSource(), Optional.empty()))
						.then(Commands.argument("namespace", StringArgumentType.word())
								.executes(ctx -> audit(ctx.getSource(), Optional.of(StringArgumentType.getString(ctx, "namespace"))))))
				.then(Commands.literal("export")
						.executes(ctx -> export(ctx.getSource(), Optional.empty()))
						.then(Commands.argument("namespace", StringArgumentType.word())
								.executes(ctx -> export(ctx.getSource(), Optional.of(StringArgumentType.getString(ctx, "namespace")))))));
	}

	private static int audit(CommandSourceStack source, Optional<String> namespace) {
		LootValues values = LootValueService.current();
		for (String line : values.audit(namespace)) {
			source.sendSuccess(() -> Component.literal(line), false);
		}
		return values.rows(namespace).size();
	}

	private static int export(CommandSourceStack source, Optional<String> namespace) {
		Path folder = source.getServer().getWorldPath(LevelResource.ROOT).resolve(EXPORT_FOLDER).normalize();
		Map<String, String> files = LootValueService.current().export(namespace);
		try {
			for (Map.Entry<String, String> file : files.entrySet()) {
				Path path = folder.resolve(file.getKey());
				Files.createDirectories(path.getParent());
				Files.writeString(path, file.getValue());
			}
		} catch (IOException e) {
			source.sendFailure(Component.literal("Could not export loot values to " + folder + ": " + e.getMessage()));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("Exported " + files.size() + " files to " + folder), true);
		return files.size();
	}
}
