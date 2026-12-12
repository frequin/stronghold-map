package io.github.frequin.strongholdmap.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.storage.LevelResource;

import io.github.frequin.strongholdmap.lootvalue.LootValueService;

/**
 * Settings changed by datapack then {@code /reload}. Each test has its own environment, hence
 * its own batch: a reload changes the values for every test running at the same time.
 */
public class WaypointReloadGameTests {

	private static final String REFERENCE = "minecraft:chests/end_city_treasure";
	private static final String VILLAGE = "minecraft:chests/village/village_plains_house";

	@GameTest(environment = "stronghold_map-gametest:reload_imposed_value", maxTicks = 1200)
	public void aVillageTableImposedAtOneGivesAWaypointOneTimeInTwoAfterReload(GameTestHelper helper) {
		Path pack = pack(helper, "stronghold_map_test_village", Map.of("data/minecraft/loot_value/chests/village/village_plains_house.json", "{ \"value\": 1 }"));
		helper.startSequence()
			.thenExecute(() -> {
				helper.assertTrue(LootValueService.current().effectiveValue(VILLAGE) < 0.5, "village value before " + LootValueService.current().effectiveValue(VILLAGE));
				WaypointContainerGameTests.command(helper, "reload");
			})
			.thenWaitUntil(() -> helper.assertTrue(LootValueService.current().effectiveValue(VILLAGE) == 1, "not reloaded yet"))
			.thenExecute(() -> {
				int waypoints = WaypointContainerGameTests.chestsPlacedByCommand(helper, VILLAGE, 1000);
				helper.assertTrue(waypoints > 400 && waypoints < 600, "Waypoints in 1000 village chests imposed at 1: " + waypoints);
				delete(pack);
				WaypointContainerGameTests.command(helper, "reload");
			})
			.thenWaitUntil(() -> helper.assertTrue(LootValueService.current().effectiveValue(VILLAGE) < 0.5, "not restored yet"))
			.thenSucceed();
	}

	@GameTest(environment = "stronghold_map-gametest:reload_max_chance", maxTicks = 1200)
	public void noMoreWaypointsAfterSettingMaxChanceToZeroAndReloading(GameTestHelper helper) {
		Path pack = pack(helper, "stronghold_map_test_max_chance", Map.of("data/stronghold_map/loot_value_settings.json", "{ \"max_chance\": 0 }"));
		helper.startSequence()
			.thenExecute(() -> {
				helper.assertTrue(LootValueService.current().chance(REFERENCE) == 0.5, "chance before " + LootValueService.current().chance(REFERENCE));
				WaypointContainerGameTests.command(helper, "reload");
			})
			.thenWaitUntil(() -> helper.assertTrue(LootValueService.current().chance(REFERENCE) == 0, "not reloaded yet"))
			.thenExecute(() -> {
				int waypoints = WaypointContainerGameTests.chestsPlacedByCommand(helper, REFERENCE, 200);
				helper.assertTrue(waypoints == 0, "Waypoints in 200 reference chests with max_chance 0: " + waypoints);
				delete(pack);
				WaypointContainerGameTests.command(helper, "reload");
			})
			.thenWaitUntil(() -> helper.assertTrue(LootValueService.current().chance(REFERENCE) == 0.5, "not restored yet"))
			.thenSucceed();
	}

	/** Writes a datapack in the world's datapacks folder, found by the next {@code /reload}. */
	private static Path pack(GameTestHelper helper, String name, Map<String, String> files) {
		Path pack = helper.getLevel().getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve(name);
		delete(pack);
		int format = SharedConstants.DATA_PACK_FORMAT_MAJOR;
		write(pack.resolve("pack.mcmeta"), "{ \"pack\": { \"description\": \"" + name + "\", \"min_format\": " + format + ", \"max_format\": " + format + " } }");
		files.forEach((path, contents) -> write(pack.resolve(path), contents));
		return pack;
	}

	private static void write(Path file, String contents) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, contents);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void delete(Path directory) {
		if (!Files.exists(directory)) {
			return;
		}
		try (Stream<Path> paths = Files.walk(directory)) {
			for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
				Files.delete(path);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
