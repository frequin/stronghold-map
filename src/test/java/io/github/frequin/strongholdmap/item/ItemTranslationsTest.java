package io.github.frequin.strongholdmap.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** Names and tooltips of the Waypoint and the Unlocated Map, in fr_fr and en_us. */
class ItemTranslationsTest {

	private static JsonObject lang(String code) throws Exception {
		String path = "/assets/stronghold_map/lang/" + code + ".json";
		try (InputStream in = ItemTranslationsTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is missing");
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static void assertText(JsonObject lang, String key, String expected) {
		assertNotNull(lang.get(key), key + " is missing");
		assertEquals(expected, lang.get(key).getAsString(), key);
	}

	@Test
	void frenchNamesAndTooltips() throws Exception {
		JsonObject fr = lang("fr_fr");
		assertText(fr, "item.stronghold_map.map_waypoint", "Jalon");
		assertText(fr, "item.stronghold_map.map_waypoint.tooltip", "Huit Jalons autour d'une carte vierge forment la Carte du fort");
		assertText(fr, "item.stronghold_map.stronghold_map", "Carte du fort");
		assertText(fr, "item.stronghold_map.stronghold_map.tooltip", "Utiliser dans l'Overworld pour localiser le fort le plus proche");
	}

	@Test
	void englishNamesAndTooltips() throws Exception {
		JsonObject en = lang("en_us");
		assertText(en, "item.stronghold_map.map_waypoint", "Waypoint");
		assertText(en, "item.stronghold_map.map_waypoint.tooltip", "Eight Waypoints around an empty map make the Stronghold Map");
		assertText(en, "item.stronghold_map.stronghold_map", "Stronghold Map");
		assertText(en, "item.stronghold_map.stronghold_map.tooltip", "Use in the Overworld to locate the nearest stronghold");
	}

}
