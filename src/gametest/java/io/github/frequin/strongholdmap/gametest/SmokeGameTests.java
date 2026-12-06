package io.github.frequin.strongholdmap.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

import io.github.frequin.strongholdmap.StrongholdMap;

/** The mod loads on a dedicated server on its own, without any other house mod. */
public class SmokeGameTests {

	@GameTest
	public void theModLoadsOnItsOwn(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().isModLoaded(StrongholdMap.MOD_ID), "stronghold_map is not loaded");
		helper.succeed();
	}

}
