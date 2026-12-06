package io.github.frequin.strongholdmap;

import net.fabricmc.api.ClientModInitializer;

import io.github.frequin.strongholdmap.network.ClientRequirementClient;

public class StrongholdMapClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ClientRequirementClient.register();
	}

}
