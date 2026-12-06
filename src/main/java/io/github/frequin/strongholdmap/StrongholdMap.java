package io.github.frequin.strongholdmap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public class StrongholdMap implements ModInitializer {

	public static final String MOD_ID = "stronghold_map";
	public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

	/** Identifiant {@code stronghold_map:<path>}. */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		LOGGER.info("Stronghold Map loaded");
	}

}
