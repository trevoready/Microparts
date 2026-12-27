# Microparts

A Fabric library for blocks made of parts smaller than a block: strips, posts, slabs, corners, thin lines of water. Any material, any number of parts in one block space.

## Versions

| Minecraft | Branch | Microparts |
|---|---|---|
| 26.4.1 | `master` | 0.4.x |
| 1.21.1 | `mc/1.21.1` | 0.3.x |

## Use it from another mod

1. Publish it locally: `./gradlew publishToMavenLocal` (Gradle needs JDK 25 for Loom 1.20).
2. In the other mod's `build.gradle`:

```groovy
repositories { mavenLocal() }
dependencies {
    // 26.x (unobfuscated): implementation; on 1.21.1 use modImplementation and 0.3.0
    implementation "com.microparts:microparts:0.4.1"
    include "com.microparts:microparts:0.4.1"   // bundle it inside your jar
}
```

3. Add `"microparts": "*"` to `depends` in your `fabric.mod.json`.

## API (server side)

```java
// A stone post with a line of water running past it, gone again in 10 seconds.
MicroBlocks.set(level, pos, List.of(
        MicroPart.box(6, 0, 6, 10, 16, 10, Blocks.STONE.defaultBlockState()),
        MicroPart.fluid(0, 0, 7, 6, 1, 9, Fluids.WATER)),
    Block.UPDATE_ALL, 200);

MicroBlocks.get(level, pos);           // the parts there
MicroBlocks.add(level, pos, part);     // one more part
MicroBlocks.keep(level, pos, 200);     // push back a temporary block's removal
MicroBlocks.remove(level, pos, Block.UPDATE_ALL);
MicroBlocks.is(state);                 // is this a microblock?
```

- **Parts** are boxes in sixteenths (0..16 per axis) with a material, which is any block state. Each face uses the texture and tint that material shows on that side, lined up with the world grid. A fluid's block state (`MicroPart.fluid`) draws with the fluid's own textures and colour, see-through.
- **Flags:** `SOLID` parts collide and `OUTLINE` parts can be targeted. `MicroPart.box` gives both and `MicroPart.fluid` gives neither.
- **Soft microblocks:** a block with no solid part uses `microparts:micro_soft`. Nothing collides with it, and placing a block or pouring water replaces it, like grass. With any solid part it uses `microparts:micro`.
- **Temporary blocks:** with a lifetime, the block removes itself when the time is up, even across restarts (a scheduled block tick saved with the chunk).
- **Breaking:** it is as hard to break as its hardest part's material. It drops nothing; the mod that placed the parts decides what breaking gives back.
- **Light:** it lets light through and never hides its neighbours' faces.

## How it works

`MicroBlockEntity` holds the parts, saves them with the chunk and syncs them to clients. `MicroModel` is a Fabric Renderer API block state model that reads them as block entity render data and emits one quad per part face. The blend mode comes from the material (translucent for water and glass), and faces on the block's edge are culled against full neighbours.

## Not in yet

Player items or tools for placing parts, per-part breaking, item models, and merging of hidden faces between touching parts.

## License

MIT. See [LICENSE](LICENSE).
