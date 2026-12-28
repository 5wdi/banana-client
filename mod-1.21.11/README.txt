Banana OS - Fabric mod for Minecraft 1.21.11

Build:  set JAVA_HOME to a Java 25 JDK, then run  gradlew.bat build   (the jar lands in build\libs)
        banana-os-... is the PC + the mod menu, banana-client-... is just the mod menu
Test:   gradlew.bat runClientGameTest   (opens the game, clicks through the menu, saves screenshots)

Change the Discord link:  src\main\java\com\bananaos\BananaOs.java
Change pictures:          src\main\resources\assets\bananaos\textures  (gui = wallpaper and logo, icons, symbols)
Change startup sound:     src\main\resources\assets\bananaos\sounds\startup.ogg

The Inter font is used under the SIL Open Font License (see assets\bananaos\font\ofl-inter.txt).
