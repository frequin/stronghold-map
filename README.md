# Stronghold Map

Stronghold Map is a Minecraft (Fabric) mod that turns finding the End portal stronghold into an exploration goal: Ender eyes no longer show the way, a map does.

- Throwing an Ender eye does nothing (gamerule `stronghold_map:block_eye_throw`). Eyes still fill the portal frame.
- Loot chests, barrels and chest minecarts may contain a **Waypoint**. The richer the loot table, the higher the chance (loot value computed from a point scale, overridable by datapack); each Waypoint already found in a structure lowers the chance of its other containers.
- Eight Waypoints around an empty map craft a **Stronghold Map**. Its first use in the Overworld locates the nearest stronghold and turns it into a filled map with an Ender eye marker.
- The wandering trader buys one Waypoint for an enchanted golden apple.
- `/lootvalue audit` and `/lootvalue export` to inspect and tune loot values.

Status: in development. Design decisions are recorded in [docs/adr](docs/adr).

## Requirements

Minecraft 26.3 with [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api). Required on both the server and every client.

## Configuration

No config file. Everything is a gamerule or datapack content.

| What | Where |
|---|---|
| Block Ender eye throw (default `true`) | gamerule `stronghold_map:block_eye_throw` |
| Reference table, `max_chance`, `exponent`, `structure_divisor`, point scale | `data/stronghold_map/loot_value_settings.json` (replaced as a whole, reread on `/reload`) |
| Imposed loot value of table `<ns>:<path>` | `data/<ns>/loot_value/<path>.json`, `{ "value": 0.5 }`; honours `fabric:load_conditions` |
| Recipe | `data/stronghold_map/recipe/stronghold_map.json` |
| Wandering trader offer | `data/stronghold_map/villager_trade/waypoint_for_enchanted_golden_apple.json` (needs a world reload) |
| Strongholds the map can target | structure tag `stronghold_map:target_strongholds` |
| Structures whose containers never get a Waypoint | structure tag `stronghold_map:waypoint_excluded_structures` |
| Containers that can get a Waypoint | block tag `stronghold_map:waypoint_containers`, entity type tag `stronghold_map:waypoint_container_entities` |

Chance per container: `max_chance × value^exponent / structure_divisor^n` (defaults 0.5, 2 and 4), where `n` is the number of Waypoints already placed in the same structure instance (saved with the world). Without this, a structure with dozens of chests, such as an ancient city, would hand out several Waypoints. Containers in the End always have value 0.

Commands (op level 2): `/lootvalue audit [namespace]` lists every table's points, computed and imposed values and chance; `/lootvalue export [namespace]` writes one `{ "value": … }` file per table under `<world>/stronghold_map/loot_value_export/`, ready to copy into a datapack.

## License

MIT
