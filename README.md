# Nook Cask & Cup

A drinks add-on to [Nookworks](https://www.curseforge.com/minecraft/mc-mods/nookworks) and
[Nook Technology](https://www.curseforge.com/minecraft/mc-mods/nook-technology) for Minecraft Java Edition on NeoForge:
grow grapes, barley, hops, tea and coffee, turn them into wine, beer, whisky, vodka, tea, espresso and cocoa with the
machines of a winery, a brewery, a distillery and a café, and serve them at a bar or a café you build.

- Download: [CurseForge](https://www.curseforge.com/minecraft/mc-mods/nook-cask-cup)
- Player guide (English, 日本語, 简体中文, 繁體中文, 한국어, Español, Русский, Português): <https://riftwright.github.io/nook-cask-cup-guide/>
- Changes: [CHANGELOG.md](CHANGELOG.md)

This repository is the mod's source, updated at each release. Nook Cask & Cup is a personal project:
bug reports are welcome (Issues, or the comments on CurseForge), but pull requests are not accepted.

## For modpack makers

Nook Cask & Cup is MIT-licensed, so you can include it in any modpack. It needs Nookworks and Nook Technology on both the
client and the server.

- **Machine recipes** are data maps in `data/nookcask/data_maps/`, by item or by liquid, so a data pack can add to them or
  change them. The Samovar, the Espresso Machine and the Cocoa Pot each serve a drink of their own and have none.
- **Crafting recipes** are ordinary JSON files in `data/nookcask/recipe/`; a data pack replaces one by using the same id.
- **Shared tags.** Crops, seeds, drinks and liquids are in the common `c:` tags other mods use.

Nook Cask & Cup adds nothing to world generation. New plants come from Nookworks' Sifter and from the Wandering Trader.

## Building

Requires a Java 25 JDK. The build compiles against the published Nookworks and Nook Technology jars in `libs/`.

```
./gradlew build                # the jar in build/libs
./gradlew runGameTestServer    # the in-game test suite (fails on any failure)
./gradlew runClient            # a development client
```

`runClient` runs on a Nookworks development jar, `libs/nookworks-dev-<version>.jar` (the version `build.gradle` names), which
is not included here: build it from [Riftwright/nookworks](https://github.com/Riftwright/nookworks) at the matching release.

On Windows, `tools/gradle.ps1 <task>` (or `tools/gradle.sh` from Git Bash or WSL) finds a Java 25 JDK for you.

The textures, models and much of the data are made by the scripts under `tools/` (Python 3,
`pip install -r tools/requirements.txt`): `tools/gen_all.py` runs them all. They use the texture kit and the language files of
Nookworks, from its own repository ([Riftwright/nookworks](https://github.com/Riftwright/nookworks)), which they look for in a
folder named `mine_mod` beside this one.

## How it is made

Nook Cask & Cup is made with the help of AI, under the author's direction.

## License

MIT - see [LICENSE](LICENSE). The add-on's textures and sounds are its own, but for a few sounds that are Nookworks'. No
vanilla images are included (its models refer to vanilla's textures where they use them).

---

自作のマイクラMod「Nook Cask & Cup」（Nookworks と Nook Technology のアドオン）のソースコードです（リリースごとに公開しています）。
個人で作っているModなので、不具合の報告は歓迎しますが（Issue か CurseForge のコメントへ）、プルリクエストは受け付けていません。
