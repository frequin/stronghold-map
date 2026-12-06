# Stronghold Map

Stronghold Map is a Minecraft (Fabric) mod that turns finding the End portal stronghold into an exploration goal: Ender eyes no longer show the way, a map does.

- Throwing an Ender eye does nothing (gamerule `stronghold_map:block_eye_throw`). Eyes still fill the portal frame.
- Eight Waypoints around an empty map craft a **Stronghold Map**.

Status: in development.

## Requirements

Minecraft 26.3 with [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api). Required on both the server and every client.

## Configuration

No config file. Everything is a gamerule or datapack content.

| What | Where |
|---|---|
| Block Ender eye throw (default `true`) | gamerule `stronghold_map:block_eye_throw` |
| Recipe | `data/stronghold_map/recipe/stronghold_map.json` |

## License

MIT
