<p align="center">
  <img src="docs/images/banner.jpg" alt="uxmJumpPads: pads that throw players across the lobby" width="100%">
</p>

<p align="center">
  <a href="https://github.com/UXPLIMA/uxm-jumppads/releases/latest"><img alt="Release" src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fraw.githubusercontent.com%2FUXPLIMA%2Fuxm-jumppads%2Fmain%2F.release-please-manifest.json&query=%24%5B%27.%27%5D&label=release&prefix=v&color=4c9a2a"></a>
  <a href="https://github.com/UXPLIMA/uxm-jumppads/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/UXPLIMA/uxm-jumppads/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Paper | Folia 26.2+" src="https://img.shields.io/badge/Paper%20%7C%20Folia-26.2%2B-62b47a">
  <img alt="GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue">
</p>

**uxmJumpPads** turns blocks into pads that throw players. Any block that matches a pad type throws the way the
player faces, and a single block can be set to throw every player one fixed way. Each type has its own speed,
permission and effects. Every pad type and line a player reads is a plain file, in seven languages.

One jar, nothing else required.

**[Download](https://github.com/UXPLIMA/uxm-jumppads/releases/latest)** ·
**[Manual](https://docs.uxplima.com/minecraft/plugins/uxmjumppads)** ·
**[Report a bug](https://github.com/UXPLIMA/uxm-jumppads/issues)**

## What it does

### Build a pad

<img src="docs/images/world.jpg" alt="Two light weighted pressure plates on redstone blocks and a slime block on an emerald block, set in a grassy hill" width="100%">

The shipped `classic` pad is a light weighted pressure plate on a redstone block, and `bounce` is a slime block on an
emerald block. Build them anywhere and they throw; the same plate on any other block stays a plate. Your own types
name any block on top of any other.

### Or set one

Stand on a block, face the way it should throw and run `/uxmjumppads set <type>`. That block throws every player
that way, whichever way they face. `/uxmjumppads list` shows them and `remove` takes one off.

### Off they go

<img src="docs/images/fly.jpg" alt="A player in the air over the hillside after a pad threw them" width="100%">

Each type sets a forward and an upward speed, and runs effect lines such as a sound, particles, a message or a title
when it throws. The first fall after a throw costs nothing, and a pad never throws the same player twice in a moment
or again when they land back on it.

## Install

Download `uxmJumpPads-<version>.jar` from the [latest release](https://github.com/UXPLIMA/uxm-jumppads/releases/latest),
check it against `SHA256SUMS`, put it in `plugins/` and start the server. Paper or Folia 26.2 or later, Java 25.
More in [the manual](https://docs.uxplima.com/minecraft/plugins/uxmjumppads).

## Build

```sh
./gradlew build       # format check, static analysis, the shaded jar and its check
./gradlew runServer   # a local Paper server with the plugin
```

More in [docs/README.md](docs/README.md). Every picture on this page was taken in game on a test server.

By [UXPLIMA](https://github.com/UXPLIMA) · GPL-3.0
