<img src="website/img/banana.png" width="96" alt="">

# Banana Client

A free Fabric mod for Minecraft 1.21.10, 1.21.11, 26.2 and 26.3.

- **Banana Client** is the mod menu on Right Shift: keystrokes, FPS, ping, compass and more on your screen, and an editor to move and resize them and Minecraft's own HUD. There is also a Banana Hotbar, Zoom, Hand FOV, Free Look, Chat Tweaks and Banana Blur (motion blur). Right click a mod for its key and settings.
- **Bananas, Jakes Cat and 5wdis Cat** ride on your head or shoulder, or lie in your arms (press U). Press H or right click one to pet it, press J to sit it down on the block you look at or call it back, and give it Christmas lights in its settings.
- **45 pets** that follow you, from a sniffer to an axolotl, up to half as tall as you. Press U to pick yours up and J to set it down somewhere.
- **An emote wheel** (press B) with The Worm, Fresh Squeezed, Smooth Step, Banana Split and Hold This L. Look at somebody who dances and press B to dance with them, in step. Also totem pops, kill effects, a Tab list that slides down and a banana next to your name.
- **Friends, giveaways and seeing each other's cats and pets** work through our online server, which is in `server`. The menu asks you once before it goes online, and it never reads your login token.

![The Banana Client menu](website/img/menu.jpg)

## Download

You get the files in our Discord: https://discord.gg/bananaclient

1. Join and put on our **BANA** server tag. You must have it on to download.
2. Open #download and pick your Minecraft version.
3. Put the file in your `mods` folder. You need the [Fabric Loader](https://fabricmc.net/use). Delete any older Banana Client or Banana OS file:

| Minecraft | File |
|---|---|
| 1.21.10 | `banana-client-mc1.21.10-2.1.2.jar` |
| 1.21.11 | `banana-client-mc1.21.11-2.1.2.jar` |
| 26.2 | `banana-client-mc26.2-2.1.2.jar` |
| 26.3 | `banana-client-mc26.3-2.1.2.jar` |

Versions before 1.11 also came as Banana OS, which turned the title screen into a PC. That part is gone; its code is still in the history, under the tag `with-banana-os`.

## What's in here

| Folder | What it is |
|---|---|
| `mod-1.21.10` | The mod for Minecraft 1.21.10 |
| `mod-1.21.11` | The mod for Minecraft 1.21.11 |
| `mod-26.2` | The mod for Minecraft 26.2 |
| `mod-26.3` | The mod for Minecraft 26.3 |
| `server` | The online server, for Cloudflare. Its README says how to start it |
| `website` | The website, plain HTML, CSS and JavaScript. Open `index.html` to run it |

## Build it yourself

You need a Java 25 JDK. In the folder for your version, like `mod-26.3`, run:

```
gradlew.bat build
```

(`./gradlew build` on Mac and Linux.) The file lands in `build/libs`. The 2.1.2 downloads were built from this code. If you build them yourself, every file inside is the same.

## License

The code is under the [MIT License](LICENSE), so you can use, change and share it as long as you keep the license text.

Not covered by it:

- The Inter font is under the SIL Open Font License (`assets/bananaos/font/ofl-inter.txt`).

Not made by or connected to Mojang or Microsoft.
