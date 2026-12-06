package io.github.frequin.strongholdmap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

import io.github.frequin.strongholdmap.network.ClientRequirement;

public class StrongholdMap implements ModInitializer {

	public static final String MOD_ID = "stronghold_map";
	public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

	/** Identifiant {@code stronghold_map:<path>}. */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		io.github.frequin.strongholdmap.eyethrow.EyeThrowBlocking.init();
		ClientRequirement.register();
		io.github.frequin.strongholdmap.item.ModItems.init();
		io.github.frequin.strongholdmap.map.StrongholdMapLocation.registerDecorationType();
		LOGGER.info("Stronghold Map loaded");
		io.github.frequin.strongholdmap.lootvalue.LootValueService.init();
	}

}
