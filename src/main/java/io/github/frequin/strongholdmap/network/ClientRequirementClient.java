package io.github.frequin.strongholdmap.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;

/** Client half of {@link ClientRequirement}. */
public final class ClientRequirementClient {

	private ClientRequirementClient() {
	}

	/** Registering a receiver is what makes the client declare the handshake channel to the server. */
	public static void register() {
		ClientConfigurationNetworking.registerGlobalReceiver(ClientRequirement.HandshakePayload.TYPE, (payload, context) -> {
		});
	}
}
