# Philiox Axiom Addons

Fabric client addon for [Axiom](https://axiom.moulberry.com) on Minecraft 1.21.11 (Axiom 6.1.5).

- Extra shapes in Axiom's Shape Tool, with optional smoothing using stairs, slabs and walls
- The extra shapes also as brush shapes in every Axiom brush tool (rock, painter, smooth, blend, roughen, melt, weld, shatter, distort and more)
- Philiox Modern GUI theme
- Tools: tree generator, bridge, ship builder, ocean waves, ocean painter, weathering, ruins,
  gradient fill (20 styles), colour palette, block displays, weather particles (glass rain and snow) with 13 effects (fire, aura, heat, mist, magic, frost, corruption, electric, lightning, tornado, cloud, fog, lava), explosions, time travel decay, cave generator, crystals and geodes, forest painter with giant trees, rocks and bushes, vines and roots, river and waterfall, mountain brush, erosion, black hole and vortex, sky creator (clouds, birds, floating islands, rainbow, balloons, sun and moon), portal generator (10 shapes, 10 styles), each with its own tool bar icon
- Block filter for Nexo custom blocks, a blacklist and full blocks only (also for Autoshade)

## Building

Axiom is closed source and not on any Maven repository, so its jars are not part of this repo.
Put these files into `libs/` before building:

| File | Source |
|------|--------|
| `axiom-6.1.5.jar` | the Axiom mod jar |
| `axiomclientapi-6.1.5.jar` | `META-INF/jars/` inside the Axiom jar |
| `mixinconstraints-1.0.9.jar` | `META-INF/jars/` inside the Axiom jar |
| `lattice-1.3.0.jar` | `META-INF/jars/` inside the Axiom jar |

Then build with Java 21:

```
./gradlew build
```

The mod jar ends up in `build/libs/`.
