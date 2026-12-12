# Philiox Axiom Addons

Fabric client addon for [Axiom](https://axiom.moulberry.com) on Minecraft 1.21.11 (Axiom 6.1.3 to 6.2.x, built against 6.2.0).

- Extra shapes in Axiom's Shape Tool, with optional smoothing using stairs, slabs and walls
- Toy shapes for cartoon worlds in many colours (ring stacker, toy blocks, colourful stone stacks and piles, lollipop trees, spinning top, rocket, balloons, toy house, toy car, bead arch, castle tower)
- The extra shapes also as brush shapes in every Axiom brush tool (rock, painter, smooth, blend, roughen, melt, weld, shatter, distort and more)
- Philiox Modern GUI theme
- Tools: tree generator, bridge, ship builder, ocean waves, ocean painter, weathering, ruins,
  gradient fill (20 styles), colour palette, block displays, weather particles (glass rain and snow) with 13 effects (fire, aura, heat, mist, magic, frost, corruption, electric, lightning, tornado, cloud, fog, lava), explosions, time travel decay, cave generator, crystals and geodes, forest painter with giant trees, rocks and bushes, vines and roots, river and waterfall, mountain brush, erosion, black hole and vortex, sky creator (clouds, birds, floating islands, rainbow, balloons, sun and moon), portal generator (10 shapes, 10 styles), island generator, image statues, fantasy plants, asteroids, dungeons, cave decoration, coral reefs, roads and paths (12 styles with curbs and street lamps), working rails and roller coasters, canyons and mesas, fields and gardens (9 kinds), dragon and creature skeletons, floating chains and crystal bridges, a world tree with platforms, light and shadow painting a clutter brush (11 themes) and desert tools (painted dunes, oasis, cacti and desert plants and desert rocks with arches and yardangs, plus pyramids, obelisks and colonnades), each with its own tool bar icon
- Gradient fill along a clicked curve
- Floor patterns in the gradient fill: bricks, wood floors, carpets and tiles made of fixed blocks, no transition
- Category replacer: swap wood types, block families (stone bricks to deepslate bricks with every stair, slab and wall), colours, copper age or any part of the block ID, keeping shapes and facing
- Block filter for Nexo custom blocks, a blacklist and full blocks only (also for Autoshade)

## Building

Axiom is closed source and not on any Maven repository, so its jars are not part of this repo.
Put these files into `libs/` before building:

| File | Source |
|------|--------|
| `axiom-6.2.0.jar` | the Axiom mod jar |
| `axiomclientapi-6.2.0.jar` | `META-INF/jars/` inside the Axiom jar |
| `mixinconstraints-1.0.9.jar` | `META-INF/jars/` inside the Axiom jar |
| `lattice-1.3.0.jar` | `META-INF/jars/` inside the Axiom jar |

Then build with Java 21:

```
./gradlew build
```

The mod jar ends up in `build/libs/`.
