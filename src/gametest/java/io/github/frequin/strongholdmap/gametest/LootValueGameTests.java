package io.github.frequin.strongholdmap.gametest;

import java.util.List;
import java.util.Optional;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

import io.github.frequin.strongholdmap.lootvalue.LootValueService;
import io.github.frequin.strongholdmap.lootvalue.LootValues;

public class LootValueGameTests {

	private static final String END_CITY = "minecraft:chests/end_city_treasure";
	private static final String PLAINS_HOUSE = "minecraft:chests/village/village_plains_house";

	@GameTest
	public void everyLootTableIsRatedAtDataLoad(GameTestHelper helper) {
		LootValues values = LootValueService.current();

		helper.assertTrue(values.size() > 1000, "rated tables: " + values.size());
		helper.assertTrue(values.warning().isEmpty(), "warning: " + values.warning());
		helper.succeed();
	}

	@GameTest
	public void endCityTreasureIsTheReferenceAtAboutFourteenPoints(GameTestHelper helper) {
		LootValues values = LootValueService.current();
		LootValues.Row endCity = values.row(END_CITY).orElseThrow();

		helper.assertTrue(END_CITY.equals(values.referenceTable()), "reference " + values.referenceTable());
		helper.assertTrue(Math.abs(endCity.points() - 14.14) < 0.05, "end city points " + endCity.points());
		helper.assertTrue(endCity.computed() == 1, "end city value " + endCity.computed());
		helper.assertTrue(Math.abs(values.chance(END_CITY) - 0.5) < 1e-9, "end city chance " + values.chance(END_CITY));
		helper.succeed();
	}

	@GameTest
	public void villagePlainsHouseIsWorthAlmostNothing(GameTestHelper helper) {
		double value = LootValueService.current().effectiveValue(PLAINS_HOUSE);

		helper.assertTrue(LootValueService.current().row(PLAINS_HOUSE).isPresent(), "plains house is rated");
		helper.assertTrue(value < 0.02, "plains house value " + value);
		helper.succeed();
	}

	@GameTest
	public void nestedAndEnchantedTablesGetPoints(GameTestHelper helper) {
		// trial chamber ominous rewards reach their loot through nested tables and set_enchantments
		double ominous = LootValueService.current().row("minecraft:chests/trial_chambers/reward_ominous").orElseThrow().points();
		double buried = LootValueService.current().row("minecraft:chests/buried_treasure").orElseThrow().points();

		helper.assertTrue(ominous > 0, "reward_ominous points " + ominous);
		helper.assertTrue(buried > 0, "buried_treasure points " + buried);
		helper.succeed();
	}

	@GameTest
	public void auditListsTheNamespaceByDecreasingValueAndEndsWithTheReference(GameTestHelper helper) throws CommandSyntaxException {
		MinecraftServer server = helper.getLevel().getServer();
		List<String> lines = LootValueService.current().audit(Optional.of("minecraft"));

		int listed = server.getCommands().getDispatcher().execute("lootvalue audit minecraft", server.createCommandSourceStack());

		helper.assertTrue(listed == lines.size() - 2, "command listed " + listed);
		helper.assertTrue(lines.get(1).startsWith("minecraft:") && lines.get(1).contains(" 1.000 - "), "first row " + lines.get(1));
		helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith(END_CITY + " ")), "end city listed");
		helper.assertTrue(lines.getLast().startsWith("reference table: " + END_CITY + " (14.1"), "last line " + lines.getLast());
		double previous = Double.MAX_VALUE;
		for (String line : lines.subList(1, lines.size() - 1)) {
			// effective value: imposed if any, else computed
			String[] columns = line.split(" ");
			double value = Double.parseDouble(columns[3].equals("-") ? columns[2] : columns[3]);
			helper.assertTrue(value <= previous, "not sorted at " + line);
			previous = value;
		}
		helper.succeed();
	}
}
