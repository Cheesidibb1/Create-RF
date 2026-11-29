# Create RF

NeoForge 1.21.1 radio mod. Radio waves are simulated from physics rather than faked with a "range" number.

## Build

```
./gradlew build          # jar in build/libs
./gradlew runClient      # dev client
python tools/gen_assets.py   # regenerate textures/models/recipes/lang
```

Java 21. CC: Tweaked is a `compileOnly` dependency (maven.squiddev.cc); Create, Sable and Aeronautics are reached
through reflection, so none of them is required at compile time or run time.

## Content

| Item / block | What it does |
|---|---|
| **Portable Radio** | One-block transceiver, FE powered. Right-click: front panel. Sneak + empty hand: pack it up with tuning and charge. Comparator output = signal strength. |
| **Walkie-Talkie** | Handheld, 0.5 m whip, FE battery. Right-click: tune. Sneak-click: mute. **V**: push-to-talk. |
| **Alternator** (Create) | Shaft rotation to FE: 2 FE/t per RPM at 4 SU per RPM, pushed into any touching radio or battery. Exists only when Create is installed. |
| **Spectrum Analyzer** | Right-click: 48-bin trace around the walkie frequency. Sneak: survey of every band ELF-EHF. |
| **Antenna parts** | Tuner, Coax, Mast, Loading Coil, Radial, Yagi Element, Dish Panel, Helix, Discone, Magnetic Loop, Patch Panel. Attach to a radio by face adjacency. |
| **Node Programmer** | Visual node editor (item, or press **N**) that generates Lua for CC: Tweaked: flow, radio, radar, math and variable nodes, live Lua preview, copy/save, example graphs. |
| **Radar (DIY)** | No radar block: put a **Dish** on a **Radio**, add a CC: Tweaked computer, and call `radio.pulse(range)` while the dish rotates (Create bearing / Aeronautics ship). |

Every block and item has Ponder scenes (hold **W** over it): radio, antenna basics, Yagi, dish, tuner, walkie-talkie, analyzer,
how radio waves travel, and building a radar. Ponder ships with Create and also works standalone.

### Modular antennas
- Masts (+ loading coils) form a monopole: resonant at `0.95 c / 4L`, also on odd harmonics. Radials improve ground loss.
- Yagi elements sharing a facing form a Yagi: gain `2.15 + 3.4 log2(n)` dBi, front-to-back ratio, length from the per-element
  size (right-click cycles it, sneak reverses). Resonance is `0.95 c / 2L`.
- Dish panels form a parabolic reflector: `G = 0.55 (pi D / lambda)^2`, pencil beam, panels count as area.
- **Helix**: wideband (about 1.6:1) axial-mode beam, `G = 15 N (C/lambda)^2 (S/lambda)`; right-click sets circumference.
- **Discone**: omnidirectional, 10:1 bandwidth from `c / 4H` upward (H = blocks stacked).
- **Magnetic loop**: tiny, 1.2% bandwidth, figure-eight with nulls along its axis; right-click tunes it from 3 MHz.
- **Phased array panel**: very directional microwave aperture (about 0.8 m^2 per panel, 70% efficient). Gain grows with the number of panels facing one way, so a big array is a pencil beam of a degree or less. Right-click sets its tuning (2-37 GHz). Can drive radar like a dish.
- **Patch panel**: flat UHF/microwave panel, 7 dBi (+3 dB per doubling of panels), right-click sets patch length.
- **Beam visualizer**: use the Spectrum Analyzer on any antenna part or radio to draw its beam cones (-3 dB bright, -10 dB faint) in the world for 20 s, with gain, beamwidth and front-to-back in chat.
- A Tuner has a GUI: live gain-versus-frequency graph of everything connected (hover for values), resonance markers,
  a +-30% trimmer and the antenna analysis. Coax adds feed loss.
- On Sable ships antenna boresights are transformed by the ship pose, so a dish on an Aeronautics airship tracks the ship.

## Spectrum, 3 Hz - 300 GHz
ELF, SLF, ULF, VLF, LF, MF, HF, VHF, UHF, SHF, EHF. `/rf bands` lists them, `/rf info 7.1M` prints wavelength, usable modes,
gas/rain/cloud attenuation, noise and per-material block loss at that frequency.
Modes: CW, SSB, AM, NFM, WFM, DATA. A mode only fits a carrier at least 10x its bandwidth (no voice at VLF).

## Propagation model
A link takes the best of four physical modes.

1. **Space wave** - Friis free-space loss; material absorption from permittivity and conductivity
   (`alpha = w sqrt(mu eps/2) sqrt(sqrt(1+tan^2)-1)`); Bullington knife-edge diffraction over terrain; earth bulge with
   k = 4/3 in earth mode; ITU-style gas (O2 60 GHz, H2O 22 GHz), rain (P.838) and cloud absorption; and **coherent
   multipath**: six probe rays from the path midpoint find specular reflectors, each reflection uses the complex Fresnel
   coefficient of the surface (vertical/horizontal polarisation, Rayleigh roughness damping) and is summed with the direct
   ray with its true phase. Smooth metal, glass and water give strong reflections; rough terrain is specularly dead at
   short wavelengths - as in reality.
2. **Ground wave** (below 30 MHz) - Norton surface-wave attenuation over soil or sea.
3. **Sky wave** (0.3-60 MHz) - F2 layer at 300 km, secant law and MUF, skip distance, multi-hop, D-layer absorption by
   time of day, near-vertical NVIS that works over mountains. Antenna gain is evaluated at the real take-off angle.
4. **Earth-ionosphere waveguide** (below 60 kHz).

Noise is ITU-style galactic/man-made floor plus night, rain and thunderstorm increases; receiver noise figure is configurable.
A message decodes when SNR meets the mode threshold; marginal links garble the text.

### What reflects and absorbs radio
- **Terrain and blocks**: every loaded block is classified automatically (sound type, tags, name) into rock, soil, sand,
  water (sea water in ocean biomes), ice, snow, wood, glass, brick, concrete, cloth, foliage or metal; partial blocks use their
  shape fill, and thin metal behaves as a mesh (aperture shielding vs wavelength).
- **Clouds and rain**: vanilla's 12-block cloud grid is rebuilt deterministically on the server (drifting at vanilla speed,
  coverage rising with weather). Paths through a cloud cell take liquid-water attenuation; rain uses biome precipitation.
  The radar sees rain and cloud as volume backscatter (Marshall-Palmer Z-R).
- **Entities**: players and mobs are tissue (eps 55, sigma 0.9), iron golems and minecarts metal, boats wood. They absorb
  along the path and are reflectors/radar targets with frequency-dependent cross-section (Rayleigh below the wavelength).
- **Sable sub-levels**: rays are transformed into the sub-level frame and marched through its real blocks.
- **Create contraptions**: same, through `AbstractContraptionEntity#toLocalVector`, block by block.
- Doppler shift from Sable velocities is applied to channel matching.

Data packs can override materials: `data/<ns>/rf_materials/*.json`
```json
{ "blocks": ["minecraft:stone", "#minecraft:logs"], "epsR": 7.0, "sigma": 0.004, "roughness": 0.5, "scatter": 1.0, "fill": 1.0 }
```

## Compatibility
| Mod | How |
|---|---|
| **Sable / Create: Aeronautics** | Reflection against Sable's companion API (`SableCompanion`, `Pose3dc`). Ships are absorbers/reflectors, antennas follow ship pose, Doppler from ship velocity. Missing or changed API disables the feature, never crashes. |
| **Create** | Rotational power through the Alternator; contraptions as rigid block frames (reflection, falls back to a bounding-box absorber if the API shape changes). |
| **CC: Tweaked** | Peripheral `rf_radio`: frequency, mode, power, `transmit`, `scan`, `getAntenna`, `getBand`, `getSignal`, event `rf_message`, plus radar via a dish: `pulse(range)` and `getDish()`. |
| **Earth platforms** | Tellus, Terrarium Expanded, Earthwoven, TFC: Real World, Vanilla Earth, Terra Vita and others (config `earthModIds`) switch on earth mode: curvature/radio horizon and real-metre skywave. Set the scale with `metersPerBlock` or `/rf scale <m>`. |

## Commands
`/rf bands`, `/rf info <freq>`, `/rf link <from> <to> <freq> [watts]` (full link budget breakdown),
`/rf scale [m]`, `/rf analyzer <freq>`.

## Regenerating assets
`python tools/gen_assets.py` (textures, models, lang incl. Ponder text parsed from `RfScenes.java`) and
`python tools/gen_ponder.py` (Ponder schematics). Dev runs include standalone Ponder; Create's own dev dependency is
not used because its Registrate dependency is not on a public maven.

## Known limits
- Created against the published Sable/Create/CC APIs, but only compile-tested here. Compat code is reflective and fails soft.
- Earth mods expose no common API, so detection is by mod id and scale is configured, not read.
- Voice is text based (push-to-talk text) - no voice-chat integration.
- Create contraption local-coordinate origin is assumed to match block corners; verify in game.


## Radar detection of blocks and sub-levels

With a dish or phased array on the radio, `radio.detectBlocks(range)` resolves individual blocks inside the beam (block id, position, range, bearing, SNR) and `radio.detectStructures(range)` lists Sable sub-levels and Create contraptions (name, centre, range). The node editor has Detect Blocks, Detect Structures and For Each Hit nodes. Narrow beams resolve single blocks; wide ones blur.

## Realistic chat

Normal chat is proximity-based (code from the Realistic-chat project): clear within 8 blocks, increasingly blurred out to 48, ALL CAPS shouts carry twice as far, solid blocks add blur and wool blocks stop sound entirely. Beyond voice range players have to use radios and antennas. Radio and walkie-talkie messages are not affected. Toggle it or change the ranges in the `chat` section of the common config (`proximityChat`, `clearRange`, `maxRange`).
