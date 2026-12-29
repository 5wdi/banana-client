<img src="website/img/banana.png" width="96" alt="">

# Banana Client and Banana OS

A free Fabric mod for Minecraft 1.21.11 and 26.3.

- **Banana Client** is the mod menu on Right Shift: keystrokes, FPS, ping, compass and more on your screen, an editor to drag them around, and cosmetics like cat ears and a cat on your head, on your shoulder or in your arms (press U) (Bananas or Jakes Cat).
- **Banana OS** has that menu too, and also turns the title screen into a PC with a startup screen, a lock screen, a desktop and a Start menu.

![The Banana Client menu](website/img/menu.jpg)

![The Banana OS Start menu](website/img/start-menu.jpg)

## Download

You get the files in our Discord: https://discord.gg/bananaclient

1. Join and put on our **BANA** server tag. You must have it on to download.
2. Open #download and pick what you want and your Minecraft version.
3. Put the file in your `mods` folder. You need the [Fabric Loader](https://fabricmc.net/use), and only **one** of the two files for your Minecraft version:

| | Minecraft 1.21.11 | Minecraft 26.3 |
|---|---|---|
| Banana OS + mod menu | `banana-os-mc1.21.11-1.7.1.jar` | `banana-os-mc26.3-1.7.1.jar` |
| Just the mod menu | `banana-client-mc1.21.11-1.7.1.jar` | `banana-client-mc26.3-1.7.1.jar` |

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

(`./gradlew build` on Mac and Linux.) Both files land in `build/libs`. The 1.7.1 downloads were built from this code. If you build them yourself, every file inside is the same.

## License

The code is under the [MIT License](LICENSE), so you can use, change and share it as long as you keep the license text.

Not covered by it:

- The Inter font is under the SIL Open Font License (`assets/bananaos/font/ofl-inter.txt`).
- The desktop wallpaper shows the Windows logo, which belongs to Microsoft. It isn't ours to license, so swap it out if you make your own version.

Not made by or connected to Mojang or Microsoft.
