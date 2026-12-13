package io.github.frequin.strongholdmap.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import io.github.frequin.strongholdmap.lootvalue.LootValueService;
import io.github.frequin.strongholdmap.lootvalue.LootValues;

public class ImposedValueGameTests {

	private static final String BURIED = "minecraft:chests/buried_treasure";
	private static final String END_CITY = "minecraft:chests/end_city_treasure";

	@GameTest
	public void buriedTreasureIsImposedAtOneHalfInTheAudit(GameTestHelper helper) {
		LootValues.Row buried = LootValueService.current().row(BURIED).orElseThrow();
		List<String> audit = LootValueService.current().audit(Optional.of("minecraft"));

		helper.assertTrue(buried.imposed().isPresent() && buried.imposed().getAsDouble() == 0.5, "imposed " + buried.imposed());
		helper.assertTrue(buried.effective() == 0.5, "effective " + buried.effective());
		helper.assertTrue(audit.stream().anyMatch(l -> l.startsWith(BURIED + " ") && l.endsWith(" 0.500 0.1250")),
				"audit line " + audit.stream().filter(l -> l.startsWith(BURIED)).toList());
		helper.succeed();
	}

	@GameTest
	public void anImposedValueAboveOneIsBroughtBackToOne(GameTestHelper helper) {
		LootValues.Row row = LootValueService.current().row("stronghold_map-gametest:imposed_too_high").orElseThrow();

		helper.assertTrue(row.computed() == 0, "computed " + row.computed());
		helper.assertTrue(row.effective() == 1, "effective " + row.effective());
		helper.succeed();
	}

	@GameTest
	public void anImposedValueForAMissingTableIsIgnored(GameTestHelper helper) {
		helper.assertTrue(LootValueService.current().row("stronghold_map-gametest:no_such_table").isEmpty(), "no row");
		helper.assertTrue(LootValueService.current().warning().isEmpty(), "warning " + LootValueService.current().warning());
		helper.succeed();
	}

	@GameTest
	public void anImposedValueIsReadOnlyWhenItsFabricLoadConditionsAreMet(GameTestHelper helper) {
		LootValues.Row loaded = LootValueService.current().row("stronghold_map-gametest:conditional_mod_loaded").orElseThrow();
		LootValues.Row absent = LootValueService.current().row("stronghold_map-gametest:conditional_mod_absent").orElseThrow();

		helper.assertTrue(loaded.imposed().isPresent() && loaded.imposed().getAsDouble() == 0.5, "mod loaded " + loaded.imposed());
		helper.assertTrue(absent.imposed().isEmpty(), "mod absent " + absent.imposed());
		helper.succeed();
	}

	@GameTest
	public void anImposedValueWithAMalformedLoadConditionIsIgnored(GameTestHelper helper) {
		LootValues.Row malformed = LootValueService.current().row("stronghold_map-gametest:conditional_malformed").orElseThrow();

		helper.assertTrue(malformed.imposed().isEmpty(), "malformed " + malformed.imposed());
		helper.succeed();
	}

	@GameTest
	public void exportWritesOneValidDatapackFilePerTableOfTheNamespace(GameTestHelper helper) throws CommandSyntaxException, IOException {
		MinecraftServer server = helper.getLevel().getServer();
		Path root = server.getWorldPath(LevelResource.ROOT).resolve("stronghold_map/loot_value_export");
		long tables = LootValueService.current().audit(Optional.of("minecraft")).size() - 2;

		int written = server.getCommands().getDispatcher().execute("lootvalue export minecraft", server.createCommandSourceStack());

		helper.assertTrue(written == tables, "written " + written + " of " + tables);
		Path endCity = root.resolve("data/minecraft/loot_value/chests/end_city_treasure.json");
		double endCityValue = JsonParser.parseString(Files.readString(endCity)).getAsJsonObject().get("value").getAsDouble();
		helper.assertTrue(endCityValue == 1, "end city exported " + endCityValue);
		Path buried = root.resolve("data/minecraft/loot_value/chests/buried_treasure.json");
		double buriedValue = JsonParser.parseString(Files.readString(buried)).getAsJsonObject().get("value").getAsDouble();
		double buriedComputed = LootValueService.current().row(BURIED).orElseThrow().computed();
		helper.assertTrue(Math.abs(buriedValue - buriedComputed) <= 0.005, "buried exported " + buriedValue + ", computed " + buriedComputed);
		try (Stream<Path> files = Files.walk(root.resolve("data/minecraft/loot_value"))) {
			helper.assertTrue(files.filter(Files::isRegularFile).count() == tables, "files on disk");
		}
		helper.assertTrue(END_CITY.equals(LootValueService.current().referenceTable()), "reference");
		helper.succeed();
	}
}
