package io.github.frequin.strongholdmap.eyethrow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The eye throw texts, in both shipped languages. */
class EyeThrowTranslationsTest {

	@Test
	void theBlockedMessageIsTranslated() throws IOException {
		assertEquals("L'œil de l'Ender ne montre plus le chemin : il faut une Carte du fort",
				lang("fr_fr").get("stronghold_map.eye_throw_blocked").getAsString());
		assertEquals("The Eye of Ender no longer shows the way: you need a Stronghold Map",
				lang("en_us").get("stronghold_map.eye_throw_blocked").getAsString());
	}

	@Test
	void theGameruleHasANameAndADescription() throws IOException {
		for (String code : new String[] {"fr_fr", "en_us"}) {
			JsonObject lang = lang(code);
			assertEquals(true, lang.has("gamerule.stronghold_map.block_eye_throw"), code + " gamerule name");
			assertEquals(true, lang.has("gamerule.stronghold_map.block_eye_throw.description"), code + " gamerule description");
		}
	}

	private static JsonObject lang(String code) throws IOException {
		String path = "/assets/stronghold_map/lang/" + code + ".json";
		try (Reader reader = new InputStreamReader(EyeThrowTranslationsTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}
}
