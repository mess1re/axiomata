<p align="center">
  <img src="src/main/resources/axiomata.png" alt="Axiomata" width="192">
</p>

# Axiomata

Axiomata provides the foundation for complex objects that players build and interact with directly
in the world, beyond the usual item, block and single-hitbox entity systems.

- A data-driven blueprint system with drawing quality and staged, in-world construction
- Model-based geometry for collision, interaction, moving surfaces, climbing and pathfinding
- Projectile flight, aiming, penetration, ricochets, block damage, debris and artillery particles
- Loading requirements, tool wear and timed stages for automated crews

## Installation

Install Axiomata and **Architectury API** on both the client and the server.
Fabric also requires **Fabric API** and **Forge Config API Port**.

- **Minecraft 1.20.1** — Forge or Fabric, Java 17
- **Minecraft 1.21.1** — NeoForge or Fabric, Java 21

With **Diegesis** installed, you can browse plans, unroll paper and draw directly on
the drawing table. Otherwise, the table opens its usual menu.

[Updating an existing world](docs/UPGRADING.md) · [Changelog](CHANGELOG.md)

## For mod developers

- [Developer integration](https://github.com/mess1re/axiomata/wiki/Developer-Integration)
- [Collision API](https://github.com/mess1re/axiomata/wiki/Collision-API)
- [Ballistics](https://github.com/mess1re/axiomata/wiki/Ballistics)
- [Assigning construction stages in Blockbench](tools/blockbench/README.md)
- [Contributing to Axiomata](CONTRIBUTING.md)

## License

Source code, build scripts and non-artistic data are licensed under
[LGPL-3.0-only](LICENSE). Original artistic assets are covered by
[`LICENSE-ASSETS.md`](LICENSE-ASSETS.md).
