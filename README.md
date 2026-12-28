<div align="center">

# 🎹 CRANIA
### *CRAppy maNIA: an osu!mania clone that refused to stay small*

**Hit the notes. Miss the notes. Blame the keyboard.**

</div>

---

## 🧠 Why is it called Crania?

Because it is a **CRA**ppy clone of osu!ma**NIA**. CRA + NIA. That is the entire branding department. There was no meeting.

The reasoning, reconstructed by experts:

1. osu!mania already exists, is excellent and is free.
2. The only logical response was to build it again, worse, by hand, in Java.
3. Then it needed a chart editor. Then replays. Then 14 mods, video backgrounds and a mode where you slam the keyboard like it owes you money.
4. It is now far too large to abandon and far too named "Crappy" to be taken seriously. Perfect.

## ✨ What is it?

Crania (project folder name *OsuMania*, for plausible deniability) is a free, fan-made rhythm game for the desktop. Rectangles fall from the sky.
You press buttons at them. The game then judges you, from **MARVELOUS** to **MISS**, and it is not gentle. It ships with no songs:
drop in your own `.osz` packs, convert standard, taiko or catch maps to mania, or open the editor and commit your own crimes.
It runs on Windows, macOS and Linux, including computers that have never met the internet.

> Fan-made and free. Not affiliated with or endorsed by ppy Pty Ltd or osu!. The game ships without songs: add your
> own charts. Fonts are Poppins under the SIL Open Font License
> (`assets/fonts/OFL.txt`). Version history: `assets/changelog.txt` (also shown in the main menu).

## 🎮 Features
*A crappy clone has no business having this many of these.*

### Play
- **1K to 9K** lane layouts, with key bindings for every count under Settings > Controls.
- **Six judgements** (MARVELOUS, PERFECT, GREAT, GOOD, BAD, MISS), osu!mania-style accuracy, combo, HP and grades up to **SS**.
- **Three timing-window styles** (ManiaClassic, CraniaClassic, FNF) with their own hold-release strictness.
- **Scroll speed** from 0.25x to 7.00x, live F3 / F4 adjustment, and **scroll velocity (SV)** charts.
- **Several note styles** (including Diamond and Ring), hold trails with adjustable opacity and a progress bar or timer.
- **Background video** support through bundled ffmpeg, so maps with a video just work.

### Mods
- **14 mods**: Easy, Hard Rock, No Fail, Sudden Death, Perfect, Auto, Key Convert, Hidden, Fade In, Flashlight, Mirror, Random, Hold Off and No Release.
- **Key Convert** plays any chart with 1 to 9 keys, the same way every time, so replays stay valid.
- **Song speed 0.50x to 2.00x** (Half Time / Double Time) with pitch-preserving time-stretching.

### Practice and replays
- **Practice mode** with loop points, checkpoints, 5 s jumps and speed from 0.5x to 2x. Nothing is saved and you can't fail.
- **Replays** for your top 10 scores per chart, plus watch-replay after any run, at playback rates from 0.25x to 7x.
- **Results analysis**: unstable rate, mean offset, early / late counts and a hit-error graph.
- **Local leaderboard** for every chart.

### Charts and importing
- **Drag in an `.osz`** or use the Import buttons. New maps get a pink **NEW** badge, and **F4** jumps to the next one.
- **Standard, taiko and catch maps are converted to mania** with a repeatable algorithm: playable patterns, anti-jack rules, accent chords and hold notes that scale with the BPM.
- Convertible charts are marked **(converted)**, and converting never changes the original `.osu`. Saving an existing mania chart in the editor **does** overwrite it, so keep a backup.

### Chart editor
- **Place taps and holds**, drag-select, mirror, delete, undo and redo, with beat snapping and zoom.
- **Timing & SV window** for BPM and scroll-velocity points, typed or stepped.
- **Song Setup** tabs for metadata, HP and OD sliders, key count, hitsound sets and more.
- **Spam sections**: mark a stretch where the player just mashes, scored by how many presses land.
- **Waveform view**, hit sounds and **test play** straight from the editor.
- **Saves standard `.osu` files** that osu! can open too.

### Under the hood
- Smooth, jitter-free song clock built on the audio position plus `nanoTime`.
- Deterministic scoring, conversion and replay playback, backed by **157 unit tests**.
- Self-contained builds: `makeDist` for a portable folder and `make-exe.bat` for a Windows `Crania.exe` that carries its own Java.

## 🚀 Quick start
*Three steps between you and public humiliation in a private room.*

1. Install **Java 17 or newer** (or build `Crania.exe`, which needs nothing).
2. Run `com.osumania.core.Main`, or `gradlew run`.
3. Drag an `.osz` file into the window and pick a song.
