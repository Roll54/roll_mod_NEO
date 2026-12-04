Loading-screen slides (the player bases shown while the game loads)
====================================================================

This folder: common/src/main/resources/assets/roll_mod/loading/
Every slide is listed in the one file slides.json, an array with one object per slide; the
images go next to it in this folder:

    [
      {
        "image": "spawn_megabase.png",
        "date": "Season 3",
        "description": "Spawn Megabase",
        "authors": "Roll54, Lorp_ooo"
      },
      {
        "image": "autumn_village.png",
        ...
      }
    ]

To add a slide, drop its image here and add an object to the array. Other .json files in this
folder are ignored. If slides.json is missing or not valid JSON, the loading screen has no slides
(see the log for "roll_mod-earlywindow").

  image        file name of the picture in this folder. PNG or JPG only (no WebP).
  date         which ModernTech season the build is from.
  description  the building's name. Shown bold, bottom left.
  authors      who built it. Shown under the name, after the season.
  winner       optional, true or false (default false): the build won a build contest. Adds a
               "Переможець будівельного конкурсу" line in the theme's accent colour above the name, and an
               accent stripe down the caption's left edge.

Keys are not case-sensitive ("Date", "AuthorS" work too). Text: Latin and Cyrillic (Ukrainian;
Ґ/ґ is drawn as Г/г).

The image is drawn to fill a 16:9 screen; anything wider or taller is cropped evenly from both
sides. 1920x1080 is ideal; it is rendered at 1708x960 (earlyWindowFBScale = 2), so smaller images
get soft, and below about 1280x720 visibly blurry. Files are shipped as they are, so keep an eye on
size: a 1080p screenshot is 2-5 MB as PNG, a few hundred KB as JPG.

Order is shuffled every launch; each slide stays 5 s, then crossfades into the next.

These files are NOT part of roll_mod's jar: :earlywindow builds them into
roll_mod-earlywindow-<version>.jar (see earlywindow/build.gradle). That jar goes in the pack's mods/
on its own, and the pack's config/fml.toml needs:
    earlyWindowProvider = "roll_mod"
    earlyWindowFBScale = 2
In dev, runClient rebuilds it and copies it into client/run/mods by itself.
