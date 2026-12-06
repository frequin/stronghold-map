package io.github.frequin.strongholdmap.lootvalue;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;

import io.github.frequin.strongholdmap.StrongholdMap;

/**
 * Minecraft glue for the Loot Value: recomputes every table's value after each data load
 * (server start, {@code /reload}), once tags are bound, and keeps the result as an immutable
 * snapshot. Not on {@code LootTableEvents.ALL_LOADED}: in 26.3 it fires before the data reload
 * listeners and before tags are bound, so item tags of the Scale would be unbound or stale.
 */
public final class LootValueService {

	private static final Logger LOGGER = LogManager.getLogger("stronghold_map/loot_value");
	private static final Identifier SETTINGS_FILE = StrongholdMap.id("loot_value_settings.json");

	private static volatile LootValues current = LootValues.EMPTY;

	private LootValueService() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> recompute(server, LootValueSettings.DEFAULTS));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
			if (success) {
				recompute(server, current.settings());
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> LootValueCommand.register(dispatcher));
	}

	/** Loot Values of the current data load. */
	public static LootValues current() {
		return current;
	}

	static void recompute(MinecraftServer server, LootValueSettings previous) {
		LootValueSettings settings = LootValueSettings.readOrKeep(readSettings(server.getResourceManager()), previous, LOGGER::error);

		Map<String, LootModel.Table> tables = new HashMap<>();
		server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).listElements().forEach(holder -> {
			String id = holder.key().identifier().toString();
			try {
				tables.put(id, LootTableReader.read(holder.value()));
			} catch (RuntimeException e) {
				LOGGER.warn("Could not read loot table {} for its loot value, counted as 0 points", id, e);
				tables.put(id, new LootModel.Table(List.of(), LootModel.Modifier.NONE));
			}
		});

		Scale scale = settings.scale(LootValueService::itemTag);
		ExpectedPoints expected = new ExpectedPoints(scale, id -> Optional.ofNullable(tables.get(id)));
		Map<String, Double> points = new HashMap<>();
		tables.keySet().forEach(id -> points.put(id, expected.of(id)));

		LootValues values = LootValues.compute(settings, points);
		current = values;
		LOGGER.info("Rated {} loot tables; reference table {} = {} points",
				values.size(), values.referenceTable(), String.format(java.util.Locale.ROOT, "%.2f", values.referencePoints()));
		values.warning().ifPresent(LOGGER::warn);
	}

	private static List<String> itemTag(String tag) {
		Identifier id = Identifier.tryParse(tag);
		if (id == null) {
			return List.of();
		}
		List<String> items = new ArrayList<>();
		for (Holder<net.minecraft.world.item.Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id))) {
			items.add(BuiltInRegistries.ITEM.getKey(item.value()).toString());
		}
		return items;
	}

	private static Optional<String> readSettings(ResourceManager resources) {
		Optional<Resource> resource = resources.getResource(SETTINGS_FILE);
		if (resource.isEmpty()) {
			return Optional.empty();
		}
		try (Reader reader = resource.get().openAsReader()) {
			StringBuilder text = new StringBuilder();
			char[] buffer = new char[4096];
			for (int n; (n = reader.read(buffer)) > 0; ) {
				text.append(buffer, 0, n);
			}
			return Optional.of(text.toString());
		} catch (IOException e) {
			LOGGER.error("Could not read {}", SETTINGS_FILE, e);
			return Optional.empty();
		}
	}
}
