package io.github.frequin.strongholdmap.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** Translated texts and marker sprite of the located Stronghold Map. */
class StrongholdMapResourcesTest {

	private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

	private static InputStream open(String path) {
		InputStream in = StrongholdMapResourcesTest.class.getResourceAsStream(path);
		assertNotNull(in, path + " is missing");
		return in;
	}

	private static JsonObject lang(String code) throws Exception {
		try (InputStream in = open("/assets/stronghold_map/lang/" + code + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static void assertText(JsonObject lang, String key, String expected) {
		assertNotNull(lang.get(key), key + " is missing");
		assertEquals(expected, lang.get(key).getAsString(), key);
	}

	@Test
	void frenchLocatedMapNameAndMessage() throws Exception {
		JsonObject fr = lang("fr_fr");
		assertText(fr, "item.stronghold_map.stronghold_map.filled", "Carte du fort");
		assertText(fr, "stronghold_map.map_finds_no_stronghold", "La carte ne trouve aucun fort ici");
	}

	@Test
	void englishLocatedMapNameAndMessage() throws Exception {
		JsonObject en = lang("en_us");
		assertText(en, "item.stronghold_map.stronghold_map.filled", "Stronghold Map");
		assertText(en, "stronghold_map.map_finds_no_stronghold", "The map finds no stronghold here");
	}

	@Test
	void strongholdMarkerHasAnEightPixelSprite() throws Exception {
		String path = "/assets/stronghold_map/textures/map/decorations/stronghold.png";
		try (InputStream in = open(path)) {
			assertArrayEquals(PNG_SIGNATURE, in.readNBytes(8), "not a PNG");
		}
		try (InputStream in = open(path)) {
			BufferedImage image = ImageIO.read(in);
			assertEquals(8, image.getWidth(), "width");
			assertEquals(8, image.getHeight(), "height");
		}
	}

}
