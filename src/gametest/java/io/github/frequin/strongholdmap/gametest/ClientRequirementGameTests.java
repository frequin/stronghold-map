package io.github.frequin.strongholdmap.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.impl.networking.PayloadTypeRegistryImpl;
import net.minecraft.gametest.framework.GameTestHelper;

import io.github.frequin.strongholdmap.network.ClientRequirement;

/**
 * The server tells modded clients apart through a configuration channel that only clients with the mod
 * declare. A real client is needed to check the connection itself; this checks the server side is set up.
 */
public class ClientRequirementGameTests {

	@GameTest
	public void theServerKnowsTheChannelThatClientsWithTheModDeclare(GameTestHelper helper) {
		PayloadTypeRegistryImpl<?> clientbound = (PayloadTypeRegistryImpl<?>) PayloadTypeRegistry.clientboundConfiguration();
		helper.assertTrue(clientbound.get(ClientRequirement.HandshakePayload.TYPE) != null,
				"the stronghold_map handshake payload is not registered on the configuration channel");
		helper.succeed();
	}

}
