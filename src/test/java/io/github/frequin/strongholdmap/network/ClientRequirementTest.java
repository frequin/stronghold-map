package io.github.frequin.strongholdmap.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** A client without the mod is refused with a clear message. */
class ClientRequirementTest {

	@Test
	void aClientWithTheModIsLetIn() {
		assertEquals(Optional.empty(), ClientRequirement.refusal(true));
	}

	@Test
	void aClientWithoutTheModIsRefusedWithAMessageReadableWithoutTheMod() {
		Component reason = ClientRequirement.refusal(false).orElseThrow();
		// A client without the mod has none of our translations: the English fallback is what it shows.
		TranslatableContents contents = (TranslatableContents) reason.getContents();
		assertEquals("stronghold_map.disconnect.client_required", contents.getKey());
		assertEquals("This server requires the Stronghold Map mod on your client. Install Stronghold Map to join.",
				contents.getFallback());
	}

	@Test
	void theRefusalIsTranslatedForPlayersWhoHaveTheModLanguageFiles() throws IOException {
		assertEquals("This server requires the Stronghold Map mod on your client. Install Stronghold Map to join.",
				lang("en_us").get("stronghold_map.disconnect.client_required").getAsString());
		assertEquals("Ce serveur demande le mod Stronghold Map sur votre client. Installez Stronghold Map pour vous connecter.",
				lang("fr_fr").get("stronghold_map.disconnect.client_required").getAsString());
	}

	private static JsonObject lang(String code) throws IOException {
		String path = "/assets/stronghold_map/lang/" + code + ".json";
		try (InputStream in = ClientRequirementTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}
}
