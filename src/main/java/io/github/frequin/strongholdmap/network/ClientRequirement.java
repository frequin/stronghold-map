package io.github.frequin.strongholdmap.network;

import java.util.Optional;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import io.github.frequin.strongholdmap.StrongholdMap;

/**
 * The mod is required on both sides: a client that does not have it is refused at connection.
 *
 * <p>A client with the mod declares the {@link HandshakePayload} channel during configuration; the server
 * refuses any client that does not.
 */
public final class ClientRequirement {

	static final String REFUSAL_KEY = "stronghold_map.disconnect.client_required";

	/**
	 * Shown by a client that lacks the mod, hence lacks our translations: the English fallback is what it reads.
	 */
	static final String REFUSAL_FALLBACK =
			"This server requires the Stronghold Map mod on your client. Install Stronghold Map to join.";

	private ClientRequirement() {
	}

	/** Common side: declares the handshake channel and refuses, server side, clients that lack it. */
	public static void register() {
		PayloadTypeRegistry.clientboundConfiguration().register(HandshakePayload.TYPE, HandshakePayload.CODEC);

		// Fabric registry sync also kicks clients missing our registry entries, in the default phase of this
		// event, with a generic message. Run first so the player reads ours.
		Identifier phase = StrongholdMap.id("client_requirement");
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.register(phase, (listener, server) ->
				refusal(ServerConfigurationNetworking.canSend(listener, HandshakePayload.TYPE))
						.ifPresent(listener::disconnect));
	}

	/** Why a client is refused, or empty when it may join. */
	public static Optional<Component> refusal(boolean clientHasMod) {
		if (clientHasMod) {
			return Optional.empty();
		}
		return Optional.of(Component.translatableWithFallback(REFUSAL_KEY, REFUSAL_FALLBACK));
	}

	/** Empty configuration payload; only its channel matters. Never actually sent. */
	public record HandshakePayload() implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<HandshakePayload> TYPE =
				new CustomPacketPayload.Type<>(StrongholdMap.id("handshake"));
		public static final StreamCodec<FriendlyByteBuf, HandshakePayload> CODEC = StreamCodec.unit(new HandshakePayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
