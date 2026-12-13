package io.github.frequin.strongholdmap.lootvalue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Imposed Values: {@code data/<ns>/loot_value/<path>.json} ({@code { "value": … }}) imposes the
 * Loot Value of the table {@code <ns>:<path>}. A file may carry Fabric load conditions
 * ({@code "fabric:load_conditions"}); when they are not met, the file is ignored.
 */
public final class ImposedValues {

	/** Resource directory of the files, inside each namespace. */
	public static final String DIRECTORY = "loot_value";

	/** Key of the Fabric load conditions in a file. */
	private static final String CONDITIONS_KEY = "fabric:load_conditions";

	/** Evaluates the value of {@link #CONDITIONS_KEY}. */
	@FunctionalInterface
	public interface LoadConditions {

		/**
		 * @return whether the conditions are met
		 * @throws IllegalArgumentException when the conditions are malformed
		 */
		boolean met(JsonElement conditions);
	}

	private ImposedValues() {
	}

	/**
	 * Reads imposed value files. A file whose load conditions are not met is skipped silently. A
	 * value outside [0, 1] is brought back to the nearest bound; an invalid file (malformed load
	 * conditions included) is skipped. Out-of-range values and invalid files are reported to
	 * {@code warn}.
	 *
	 * @param files contents by resource id ({@code <ns>:loot_value/<path>.json})
	 * @param conditions evaluates the load conditions of a file that has some
	 * @return imposed value by table id
	 */
	public static Map<String, Double> read(Map<String, String> files, LoadConditions conditions, Consumer<String> warn) {
		Map<String, Double> imposed = new HashMap<>();
		files.forEach((resource, contents) -> {
			String table = tableOf(resource);
			try {
				JsonElement json = JsonParser.parseString(contents);
				if (json instanceof JsonObject object && object.has(CONDITIONS_KEY) && !conditions.met(object.get(CONDITIONS_KEY))) {
					return;
				}
				double value = value(json);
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
