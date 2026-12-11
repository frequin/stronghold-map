package io.github.frequin.strongholdmap.lootvalue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Immutable snapshot of the Loot Values of every loot table, for one data load.
 * Effective value = imposed value if any, else computed value.
 */
public final class LootValues {

	public static final LootValues EMPTY = compute(LootValueSettings.DEFAULTS, Map.of());

	public record Row(String table, double points, double computed, OptionalDouble imposed, double chance) {
		public double effective() {
			return imposed.orElse(computed);
		}
	}

	private final LootValueSettings settings;
	private final Map<String, Row> rows;
	private final double referencePoints;
	private final boolean referenceMissing;

	private LootValues(LootValueSettings settings, Map<String, Row> rows, double referencePoints, boolean referenceMissing) {
		this.settings = settings;
		this.rows = Map.copyOf(rows);
		this.referencePoints = referencePoints;
		this.referenceMissing = referenceMissing;
	}

	/** Computed value = {@code min(1, points / reference points)}; all 0 if the reference is missing or worth 0. */
	public static LootValues compute(LootValueSettings settings, Map<String, Double> pointsByTable) {
		return compute(settings, pointsByTable, Map.of());
	}

	/**
	 * Same, with Imposed Values (by table id) replacing the computed value. An imposed value for a
	 * table that does not exist is ignored.
	 */
	public static LootValues compute(LootValueSettings settings, Map<String, Double> pointsByTable, Map<String, Double> imposedByTable) {
		Double reference = pointsByTable.get(settings.referenceTable());
		boolean missing = reference == null;
		double referencePoints = missing ? 0 : reference;
		Map<String, Row> rows = new HashMap<>();
		pointsByTable.forEach((table, points) -> {
			double computed = referencePoints > 0 ? Math.min(1, points / referencePoints) : 0;
			Double imposedValue = imposedByTable.get(table);
			OptionalDouble imposed = imposedValue == null ? OptionalDouble.empty() : OptionalDouble.of(imposedValue);
			rows.put(table, new Row(table, points, computed, imposed, settings.chance(imposed.orElse(computed))));
		});
		return new LootValues(settings, rows, referencePoints, missing);
	}

	public int size() {
		return rows.size();
	}

	public Optional<Row> row(String table) {
		return Optional.ofNullable(rows.get(table));
	}

	/** Loot Value of a table; 0 for an unknown table. */
	public double effectiveValue(String table) {
		Row row = rows.get(table);
		return row == null ? 0 : row.effective();
	}

	/** Chance that a container with this table receives a Waypoint (End and excluded structures not considered). */
	public double chance(String table) {
		return settings.chance(effectiveValue(table));
	}

	/** Same, in a structure instance that already holds {@code waypointsInStructure} Waypoints. */
	public double chance(String table, int waypointsInStructure) {
		return settings.chance(effectiveValue(table), waypointsInStructure);
	}

	public String referenceTable() {
		return settings.referenceTable();
	}

	public double referencePoints() {
		return referencePoints;
	}

	public LootValueSettings settings() {
		return settings;
	}

	/** A message to log when every computed value is 0 because of the reference table. */
	public Optional<String> warning() {
		if (referenceMissing) {
			return Optional.of("Reference table " + settings.referenceTable() + " does not exist: every computed loot value is 0");
		}
		if (referencePoints <= 0) {
			return Optional.of("Reference table " + settings.referenceTable() + " is worth 0 points: every computed loot value is 0");
		}
		return Optional.empty();
	}

	/** Rows of the tables in {@code namespace} (all if empty), by decreasing effective value then table id. */
	public List<Row> rows(Optional<String> namespace) {
		return rows.values().stream()
				.filter(r -> namespace.map(ns -> r.table().startsWith(ns + ":")).orElse(true))
				.sorted(Comparator.comparingDouble(Row::effective).reversed().thenComparing(Row::table))
				.toList();
	}

	/** Lines of {@code /lootvalue audit [namespace]}: header, {@link #rows} in order, reference. */
	public List<String> audit(Optional<String> namespace) {
		List<String> lines = new ArrayList<>();
		lines.add("table points computed imposed chance");
		rows(namespace).forEach(r -> lines.add(String.format(Locale.ROOT, "%s %.2f %.3f %s %.4f", r.table(), r.points(), r.computed(),
						r.imposed().isPresent() ? String.format(Locale.ROOT, "%.3f", r.imposed().getAsDouble()) : "-", r.chance())));
		lines.add(referenceMissing
				? "reference table: " + settings.referenceTable() + " (missing, every computed value is 0)"
				: String.format(Locale.ROOT, "reference table: %s (%.2f points)", settings.referenceTable(), referencePoints));
		return lines;
	}

	/**
	 * Files of {@code /lootvalue export [namespace]}: one {@code { "value": … }} per table, with its
	 * computed value rounded to 2 decimals, by path {@code data/<ns>/loot_value/<path>.json}.
	 */
	public Map<String, String> export(Optional<String> namespace) {
		Map<String, String> files = new HashMap<>();
		rows(namespace).forEach(r -> {
			int colon = r.table().indexOf(':');
			String path = "data/" + r.table().substring(0, colon) + "/" + ImposedValues.DIRECTORY + "/"
					+ r.table().substring(colon + 1) + ".json";
			double rounded = BigDecimal.valueOf(r.computed()).setScale(2, RoundingMode.HALF_UP).doubleValue();
			files.put(path, ImposedValues.json(rounded));
		});
		return files;
	}
}
