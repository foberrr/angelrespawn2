# Angel Respawn

**Death isn't the end. It's an entrance.**

When you would die, there is no "You died!" screen. The world fades to black, a choir begins to sing,
and you descend from the heavens like an angel: winged, haloed, wrapped in god rays, with a cinematic camera
following your fall. Then you land in a burst of holy light. All in about 7 seconds.

## Features
- **No death screen**: death is cancelled and replaced by the cinematic respawn
- **Fade to black** with letterbox bars and a heartbeat / reverse-swell sound
- **Sky drop** from high above your spawn/bed, with a beam of light marking the landing spot
- **Glowing angel wings and a spinning halo** that unfurl as you fall (visible to other players too)
- **God rays, bloom, lens flares** and a blinding holy flash on landing
- **Cinematic camera**: low reveal shot, rising orbit, ground-level hero shot, landing shake, smooth return to first person
- **Original sound design**: synthesized angelic choir, heavenly harp glissando, wing beats, bell + sub impact
- **Holy shockwave** on landing knocks back and highlights nearby hostile mobs
- **Fast**: about 7 seconds start to finish; invulnerable the whole time
- Hardcore-safe: normal death in hardcore worlds (configurable)

## Requirements
Minecraft 1.21.1, Fabric Loader, [Fabric API](https://modrinth.com/mod/fabric-api), Java 21.
Install on the **client and the server** (singleplayer works out of the box).

## Config
`config/angelrespawn.json` is created on first launch:

| option | default | meaning |
|---|---|---|
| `enabled` | true | master switch |
| `keepInventory` | true | keep items when you "die" (false = items drop where you fell) |
| `disableInHardcore` | true | hardcore worlds use vanilla death |
| `landingShockwave` | true | knockback + glowing on nearby hostile mobs when you land |
| `broadcastDeathMessage` | true | show the vanilla death message in chat |
| `fadeTicks` | 25 | fade-to-black length (20 ticks = 1 s) |
| `skyHeight` | 64 | blocks above the ground you fall from |
| `landingHoldTicks` | 80 | ticks of invulnerability after landing |
| `cinematicCamera` | true | custom camera shots and FOV |
| `wings` | true | render wings and halo |
| `hideHud` | true | hide hotbar/hearts/crosshair during the cinematic |
| `godRays` | true | god rays, bloom and lens flares |

## Building
`./gradlew build` and take `build/libs/angelrespawn-<version>.jar` (not the `-sources` one).

## License
MIT
