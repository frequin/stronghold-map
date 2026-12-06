package io.github.frequin.strongholdmap.lootvalue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Imposed Values: {@code data/<ns>/loot_value/<path>.json} ({@code { "value": … }}) imposes the
 * Loot Value of the table {@code <ns>:<path>}.
 */
public final class ImposedValues {

	/** Resource directory of the files, inside each namespace. */
	public static final String DIRECTORY = "loot_value";

	private ImposedValues() {
	}

	/**
	 * Reads imposed value files. A value outside [0, 1] is brought back to the nearest bound; an
	 * invalid file is skipped. Both are reported to {@code warn}.
	 *
	 * @param files contents by resource id ({@code <ns>:loot_value/<path>.json})
	 * @return imposed value by table id
	 */
	public static Map<String, Double> read(Map<String, String> files, Consumer<String> warn) {
		Map<String, Double> imposed = new HashMap<>();
		files.forEach((resource, contents) -> {
			String table = tableOf(resource);
			try {
				double value = value(JsonParser.parseString(contents));
				if (value < 0 || value > 1) {
					double clamped = Math.clamp(value, 0, 1);
					warn.accept(String.format(Locale.ROOT, "Imposed loot value of %s is %s, out of [0, 1]: using %s",
							table, value, clamped));
					value = clamped;
				}
				imposed.put(table, value);
			} catch (JsonParseException | IllegalArgumentException e) {
				warn.accept("Invalid imposed loot value file " + resource + ", ignored: " + e.getMessage());
			}
		});
		return imposed;
	}

	/** Contents of the file imposing {@code value}, as written by the export. */
	public static String json(double value) {
		return "{ \"value\": " + value + " }\n";
	}

	/** {@code <ns>:loot_value/<path>.json} to {@code <ns>:<path>}. */
	private static String tableOf(String resource) {
		int colon = resource.indexOf(':');
		String path = resource.substring(colon + 1);
		path = path.substring(DIRECTORY.length() + 1, path.length() - ".json".length());
		return resource.substring(0, colon + 1) + path;
	}

	private static double value(JsonElement json) {
		if (!json.isJsonObject() || !(json.getAsJsonObject().get("value") instanceof JsonPrimitive p) || !p.isNumber()) {
			throw new IllegalArgumentException("expected { \"value\": <number> }");
		}
		return p.getAsDouble();
	}
}
