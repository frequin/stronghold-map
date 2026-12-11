package io.github.frequin.strongholdmap.waypoint;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import io.github.frequin.strongholdmap.StrongholdMap;

/**
 * Number of Waypoints already placed in each structure instance, saved with the world. Keys come from
 * {@link WaypointPlacement#STRUCTURE_INSTANCE_AT}.
 */
public final class StructureWaypoints extends SavedData {

	private static final Codec<StructureWaypoints> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
			.xmap(StructureWaypoints::new, data -> data.counts);

	/** No data fixer: Fabric API accepts a null {@code DataFixTypes}. */
	public static final SavedDataType<StructureWaypoints> TYPE =
			new SavedDataType<>(StrongholdMap.id("structure_waypoints"), StructureWaypoints::new, CODEC, null);

	private final Map<String, Integer> counts;

	public StructureWaypoints() {
		this(Map.of());
	}

	private StructureWaypoints(Map<String, Integer> counts) {
		this.counts = new HashMap<>(counts);
	}

	public int count(String instance) {
		return counts.getOrDefault(instance, 0);
	}

	public void increment(String instance) {
		counts.merge(instance, 1, Integer::sum);
		setDirty();
	}
}
