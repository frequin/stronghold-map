package io.github.frequin.strongholdmap.item;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Every item has its client-side item definition, model and texture. */
class ItemAssetsTest {

	private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

	private static InputStream open(String path) {
		InputStream in = ItemAssetsTest.class.getResourceAsStream(path);
		assertNotNull(in, path + " is missing");
		return in;
	}

	private static JsonObject json(String path) throws Exception {
		try (InputStream in = open(path)) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"map_waypoint", "stronghold_map"})
	void itemHasModelAndTexture(String id) throws Exception {
		JsonObject definition = json("/assets/stronghold_map/items/" + id + ".json");
		assertEquals("stronghold_map:item/" + id, definition.getAsJsonObject("model").get("model").getAsString());

		JsonObject model = json("/assets/stronghold_map/models/item/" + id + ".json");
		assertEquals("stronghold_map:item/" + id, model.getAsJsonObject("textures").get("layer0").getAsString());

		try (InputStream in = open("/assets/stronghold_map/textures/item/" + id + ".png")) {
			assertArrayEquals(PNG_SIGNATURE, in.readNBytes(8), id + ".png is not a PNG");
		}
	}

}
