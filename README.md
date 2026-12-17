# ProxAlert

Client-side Fabric mod for Minecraft 26.2. Plays a sound and posts a chat line when another player shows up nearby (entity tracking range), when someone pops a totem, and when you kill someone (with a lightning strike on top).

There's also a kill-sound-only build: no chat messages, no proximity or totem sounds, no lightning. Just the sound when you get a kill.

## Build

Needs JDK 25.

    ./gradlew build

Output in `build/libs/`:

- `proxalert-<version>.jar` - full version
- `proxalert-killsound-<version>.jar` - kill sound only

Both use the same mod id, so install one or the other, not both.

## Usage

Drop the jar into `mods/` along with Fabric API.

A player who leaves and comes back within 5 seconds isn't announced again, and the warning beep plays at most once a second.

A kill counts if you hit the player (or an end crystal near them) within 5 seconds before they die.
