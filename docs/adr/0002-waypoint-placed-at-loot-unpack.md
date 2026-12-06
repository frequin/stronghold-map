# Waypoints are placed when a container unpacks its loot, never added to loot tables

A Waypoint is drawn once per container when it generates its loot, by mixins on `RandomizableContainer.unpackLootTable` and `ContainerEntity.unpackChestVehicleLootTable`, and put in an empty slot after the vanilla loot. Adding it to loot tables (`LootTableEvents.MODIFY`) was rejected: when a table rolls, the container type is unknown, and some chest tables have misleading names (`…/vaults/…`, `…/spawners/…`), so the filter has to be the container type (block and entity tags), never the table name. It also keeps mods that copy vanilla loot tables into their own from copying the Waypoint.

## Consequences

When the container is full, two compatible stacks of the same item are merged to free a slot. This is common: vanilla spreads abundant loot across all slots.
