# Loot Value computed from expected points, not listed by hand

Every loot table in the game (vanilla, mods, datapacks) gets a **Loot Value**, so loot tables from other mods work without curation. The **Computed Value** is `min(1, points(table) / points(Reference Table))`, where `points` is the exact expected number of **Scale** points for one draw of the table, computed by walking the loot model. **Imposed Values** override it per table when the formula gets a table wrong. A hand-written list of tables and chances was rejected: it misses every table its author did not know about.

## Consequences

Without a game context, the expectation has to decide what an unknowable quantity is worth:
- a condition that depends on context (location, biome, weather, player…) counts as 50 %;
- a number only known in game (environment attribute, enchantment level, providers from other mods), and anything built on it, counts as 0;
- a nested table already being computed counts as 0 (cycle guard).
