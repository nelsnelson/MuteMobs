# MuteMobs 0.1.0 for Minecraft Java Edition 26.2 (Fabric)

Client-only. No operator permissions, server installation, entity data changes or custom packets are required. The offline preview jar is experimental: it has not been linked against the actual Minecraft/Fabric/Cloth/Mod Menu jars or launched in Minecraft. The normal Gradle build is the preferred way to verify and build the source.

## Install

Use a Minecraft 26.2 Fabric instance running Java 25 or later. Install Fabric Loader 0.19.3 or newer, Fabric API 0.154.2+26.2 or a newer 26.2 build, and Cloth Config 26.2.155 for Fabric. Mod Menu 20.0.0-beta.4 or a later 26.2 release is optional. Put the MuteMobs jar into that instance's `mods` folder. Do not install the source zip or the offline signature stubs.

## Usage

- `/mutemob` arms selection. Right-click a mob, minecart or boat with an empty main hand to toggle its individual mute. The selection click is consumed locally. Run the command again before selecting another mob or unmuting it.
- `/mutemob cancel` cancels selection.
- Press K while playing or run `/mutemob config` to open Cloth Config. Change the shortcut under Options > Controls > Key Binds. Alternatively open Mods > MuteMobs > configuration in Mod Menu.
- Choose a mob type in the searchable dropdown and click Mute all to add and save a rule. Vanilla mob types can be entered without the `minecraft:` prefix, for example `zombie`. Leave Name tag empty to mute all mobs of that type, named or unnamed, or enter the exact name tag text (case-sensitive) to mute only mobs of that type with that name. Name rules and individual selections appear alongside type rules. Adjust each rule's Volume slider from Off to 100%, or use Delete to remove it. New rules default to Off. When multiple rules match, the lowest volume applies. The Enabled/Disabled button beside the title immediately toggles and saves the global setting.
- Individual selections use the mob's persistent UUID (universally unique identifier). Name rules match any mob with the same exact custom name and type, across servers/worlds. Settings are stored in `config/mutemobs.properties`.
- Volume changes apply to attributed mob sounds as the slider moves, including sounds already playing. The settings screen does not pause a single-player world, so mob sounds can be heard while adjusting it.
- Minecart and boat type, name and individual rules work the same way as mob rules, including rolling or paddling sounds and sounds while riding.
- Use Import / Export in the settings screen to export a versioned, ASCII JSON backup to `config/mutemobs-backups/`. Click the displayed path or Show in folder to open its location. To restore one, enter an HTTPS URL or local file path and choose Fetch / Import. This replaces the current settings. Merge (replace existing) imports new rules and overwrites matching rules; Merge (keep existing) keeps matching current rules. Merges retain the current enabled/disabled setting. Before an import is applied, a JSON backup of the previous settings is saved in the same backup directory. Imported settings take effect immediately.
- Imports are limited to 1 MiB and 10,000 rules, and are validated before being saved. Web imports use HTTPS, require a public IPv4 address, do not follow redirects, reject compressed responses, and use connection and download timeouts. The client connects directly to the validated address and verifies the server's certificate. A failed import leaves the current settings in place. Hosting an export at a URL makes it accessible to whoever can access that URL.

## Sound behavior and limits

The client intercepts entity-associated and positional sound calls in ClientLevel, as well as minecart rolling sounds. A sound carrying a source entity can be matched exactly. Positional sounds are attributed to the closest matching sound-family/category mob, minecart or boat near the position. A 1.5-block radius and conservative tie handling are used; nearly overlapping entities, latency, unusual modded sounds or other sounds not routed through ClientLevel can result in missed sounds or imperfect attribution. Happy ghast and ghastling sound families also use the happy ghast type rule when no nearby entity can be identified, including when the ghast is outside entity tracking range. Individual and name rules still require an identifiable entity. Muted attributed sounds can run silently until they finish, allowing their volume to be raised while playing. This cannot change what other players hear. No global sound-volume changes are made. The registry dropdown also lists other non-mob entity types; only mobs, minecarts and boats can be muted.

## Build from source

Install a Java Development Kit (JDK) 25 and Gradle 9.5.1. From this directory, run:

```
gradle --no-daemon build
```

The normal output is `build/libs/MuteMobs-0.1.0+26.2.jar`. The GitHub Actions workflow can also build the source in a network-enabled GitHub repository. The Gradle build targets Java 21 bytecode on a Java 25 toolchain for Mixin compatibility; Minecraft itself still requires Java 25. It uses Fabric's non-remapping Loom plugin since Minecraft 26.2 is unobfuscated.

## Verification

The Gradle build runs rule, persistence, migration, and sound-attribution checks. The offline preview is compiled against manually reconstructed public API signatures, not actual dependency jars. In-game testing is needed to verify the controls and sound playback. Offline signature declarations are included for reproducibility, not for installation or normal builds.

References: https://fabricmc.net/2026/06/15/262.html ; https://github.com/shedaniel/cloth-config/tree/v26.2 ; https://aldak.netlify.app/javadoc/26.2.x/net/minecraft/client/multiplayer/clientlevel ; https://maven.fabricmc.net/docs/fabric-api-0.154.2%2B26.2/net/fabricmc/fabric/api/client/command/v2/ClientCommands.html
