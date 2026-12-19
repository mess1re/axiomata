# Updating Axiomata

Back up the world and replace the jar on both the client and the server.
Check that the mods using Axiomata support the new version before opening the world.

## Existing worlds

Built-in definitions come from the new jar. Custom data packs keep their files and can
still override those definitions. If a change seems to be missing, check for a pack
that supplies the same resource ID.

The loader fills in missing config entries and preserves valid values. A changed default
therefore only affects new entries. Leave `configVersion` alone. It tracks the file
format independently of the mod version.

## Structural cracks

Recent builds send impact cracks separately from the player's mining animation.
Both sides need support for this packet. The client and server each have a
`showBlockDamage` setting under `[blockDamage]`, enabled by default.

| File | Effect of setting it to `false` |
| --- | --- |
| `config/axiomata-client.toml` | Hides structural cracks locally. |
| `<world>/serverconfig/axiomata-ballistics-server.toml` | Clears cracks for all players and stops sending updates. |

Re-enabling the display restores cracks on loaded blocks whose damage is still active.
These settings leave accumulated damage, destruction thresholds and debris unchanged.

## Update notices

Axiomata shows a download link in chat at most once per launch. Set `showNotice = false`
under `[updates]` in `config/axiomata-client.toml` to hide it.

Forge and NeoForge use their loader's version checker. Its global setting controls the
network request and the Mods screen indicator. Fabric checks its own [update feed](../updates/fabric.json)
when notices are enabled. Updates are installed manually.
