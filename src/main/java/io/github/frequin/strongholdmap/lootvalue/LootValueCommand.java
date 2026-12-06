package io.github.frequin.strongholdmap.lootvalue;

import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /lootvalue audit [namespace]} (op level 2). Raw, untranslated output. */
public final class LootValueCommand {

	private LootValueCommand() {
	}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("lootvalue")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("audit")
						.executes(ctx -> audit(ctx.getSource(), Optional.empty()))
						.then(Commands.argument("namespace", StringArgumentType.word())
								.executes(ctx -> audit(ctx.getSource(), Optional.of(StringArgumentType.getString(ctx, "namespace")))))));
	}

	private static int audit(CommandSourceStack source, Optional<String> namespace) {
		LootValues values = LootValueService.current();
		for (String line : values.audit(namespace)) {
			source.sendSuccess(() -> Component.literal(line), false);
		}
		return values.rows(namespace).size();
	}
}
