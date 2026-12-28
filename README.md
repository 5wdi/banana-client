<img src="website/img/banana.png" width="96" alt="">

# Banana Client and Banana OS

A free Fabric mod for Minecraft 1.21.11 and 26.3.

- **Banana Client** is the mod menu on Right Shift: keystrokes, FPS, ping, compass and more on your screen, an editor to drag them around, and cosmetics like cat ears and a cat that sits on your head.
- **Banana OS** has that menu too, and also turns the title screen into a PC with a startup screen, a lock screen, a desktop and a Start menu.

![The Banana Client menu](website/img/menu.jpg)

![The Banana OS Start menu](website/img/start-menu.jpg)

## Download

The files for version 1.5.0 are in [website/files](website/files). You need the [Fabric Loader](https://fabricmc.net/use). Put **one** of the two files for your Minecraft version in your `mods` folder:

| | Minecraft 1.21.11 | Minecraft 26.3 |
|---|---|---|
| Banana OS + mod menu | `banana-os-mc1.21.11-1.5.0.jar` | `banana-os-mc26.3-1.5.0.jar` |
| Just the mod menu | `banana-client-mc1.21.11-1.5.0.jar` | `banana-client-mc26.3-1.5.0.jar` |

Questions? Join the Discord: https://discord.gg/bananaos

## What's in here

| Folder | What it is |
|---|---|
| `mod-1.21.11` | The mod for Minecraft 1.21.11 |
| `mod-26.3` | The mod for Minecraft 26.3 |
| `website` | The website, plain HTML, CSS and JavaScript. Open `index.html` to run it |

## Build it yourself

You need a Java 25 JDK. In `mod-1.21.11` or `mod-26.3`, run:

```
gradlew.bat build
```

(`./gradlew build` on Mac and Linux.) Both files land in `build/libs`. The 1.5.0 downloads were built from this code. If you build them yourself, every file inside is the same except the license line in `fabric.mod.json`, which said "All Rights Reserved" before the code was public.

## License

The code is under the [MIT License](LICENSE), so you can use, change and share it as long as you keep the license text.

Not covered by it:

- The Inter font is under the SIL Open Font License (`assets/bananaos/font/ofl-inter.txt`).
- The desktop wallpaper shows the Windows logo, which belongs to Microsoft. It isn't ours to license, so swap it out if you make your own version.

Not made by or connected to Mojang or Microsoft.
