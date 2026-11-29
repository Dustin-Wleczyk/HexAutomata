# HexAutomata for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/YukkuriC/HexAutomata) · [Pinned source and original notices](https://github.com/YukkuriC/HexAutomata/tree/09de7b3ded6510efb25b0c9e0f8d876869780114)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: YukkuriC (2024)

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`

### Optional runtime integrations

Modonomicon `[2.23.1,)`. The original documentation below describes upstream Curios and Trinkets support. The 26.3 first release excludes optional Curios. Equipped Reactive Focus behavior through Curios remains unqualified for this port.

### Pinned local build and verification inputs

- `com.klikli_dev:modonomicon-26.3-neoforge:2.23.1` (JAR and POM). [Publisher Maven instructions](https://klikli-dev.github.io/modonomicon/docs/getting-started/maven-dependencies/)
- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)

## Notices

The original notice and upstream authoring files are retained at their original paths. The port build also carries the applicable project notice. The pinned upstream source remains at the repository root. The NeoForge 26.3 implementation, build, and guide inputs live in `port/`. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# HexAutomata

[![Curseforge](https://badges.moddingx.org/curseforge/versions/1481923) ![CurseForge](https://badges.moddingx.org/curseforge/downloads/1481923)](https://www.curseforge.com/minecraft/mc-mods/hexautomata)  
[![Modrinth](https://badges.moddingx.org/modrinth/versions/hexautomata) ![Modrinth](https://badges.moddingx.org/modrinth/downloads/hexautomata)](https://modrinth.com/mod/hexautomata)

Provides items with ability listening to various game events and triggering custom spells; along with extending more possibilities about the ancient Brainsweep spell.

[<img src="https://github.com/SamsTheNerd/HexGloop/blob/73ea39b3becd/externalassets/hexdoc-badgecozy.svg?raw=true" alt="A badge for hexdoc in the style of Devins Badges" width=180>](https://yukkuric.github.io/HexAutomata)
[<img src="https://github.com/SamsTheNerd/HexGloop/blob/73ea39b3becd/externalassets/addon-badge-cozy.svg?raw=true" alt="A badge for addons.hexxy.media in the style of Devins Badges" width=160>](https://addons.hexxy.media)

## Features

> _I found a way - using the intelligence from a settled villager mind, with some special "**concepts**" from wild creatures - to create a kind of special spell-casters: **Reactive Focus**._

- `Reactive Focus`: focus bound with certain game events happening on player
    - Events to listen to:
        - enemy targeting player (without tag `#hexautomata:ignore_targeting`)
        - player taking damage (both source and attacker without tag `#hexautomata:ignore_hurt`)
        - player shooting projectile
        - projectile hit something
        - melee attack something
        - killing something
        - being teleported
    - Crafted by brainsweep recipes
        - all from `Akashic Record` as source block
    - Places to take effect:
        - Inventory (default: false)
        - Main/Off hand (default: true; takes no effect if `Inventory` set to true)
        - Ender Chest (default: false)
        - Curios/Trinkets slots (default: true)
        - _config entries controlling whether sources above are enabled_
- `Reactive Focus Nexus`: an item holding multiple Reactive Focuses
    - all inner focuses take effect as if they're outside
    - crafted with a multiblock structure, ending with another brainsweep (accepting targets with tag `#hexautomata:multi_threaded`)
      ![ritual multiblock](https://github.com/YukkuriC/HexAutomata/blob/main/doc/resources/assets/hexautomata/textures/multiblock/hexdoc/focus_bundle.png?raw=true)
- Special patterns taking effect exclusively inside triggered events

> _I am mind, and mind is media... Body is the vessel, heavy and fragile... I shall expose my mind, taking me out of the vessel, I shall see more, I ..._

- Another advancement-based progression and functions extending Brainsweep great spell :3
    - a new way of transportation

## Interop

### KubeJS

#### `HAPatches` and `PatchAction`

Allowing packmakers to patch actions the same way as `OpBrainsweep`.  
Also exposes two special errors: `USE_ORIGINAL` and `STOP_ALL` for better control over custom brainsweeps.

See also: [How to Create `PatchAction` and Inject Existing Pattern Logic](how-to/en_us/patch-action.md)

#### `BrainsweepCallback`

Exposes `BrainsweepCallback` to server/startup scripts binding, allowing custom brainsweep callbacks to be registered.  

See also: [How to Create Custom `BrainsweepCallback`](how-to/en_us/custom-brainsweep-callback.md)

**Registering a callback:**

```js
BrainsweepCallback.create(priority,
    entityId, iotaTypeId, // nullable type ids
    (entity, iota, env) => {
        // return SpellAction.Result as a normal spell action
        if (some_condition) {
            return BrainsweepCallback.buildResult(env => {
                // do something
            }, 0)
        }
        // continue to more matched callbacks with lower priority
        else if (other_condition) {
            return null
        }
        // or interrupt with `PatchAction` special errors
        throw PatchAction.STOP_ALL
    }
);
```

- `entityId` and `iotaTypeId` accept `ResourceLocation` strings. Iota type IDs under the `minecraft` namespace are automatically remapped to `hexcasting`.
- Use `BrainsweepCallback.forceSet(key, callback)` to override an existing callback registration.

### HexParse

Registers `Reactive Focus` as an item I/O handler via `HexParseAPI.CreateItemIOMethod`, enabling HexParse to read and write iotas directly from/to Reactive Focus items.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
