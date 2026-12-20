<div align="center">

# 🎹 CRANIA
### *an osu!mania-style rhythm game with a built-in chart editor*

![Version](https://img.shields.io/badge/version-1.0.21.0-ff4fa3)
![Java](https://img.shields.io/badge/Java-17%2B-5382a1)
![Engine](https://img.shields.io/badge/engine-LibGDX-e74c3c)
![Keys](https://img.shields.io/badge/keys-1K%E2%80%939K-8e6bff)

**Hit the notes. Hold the line. Make your own charts.**

</div>

---

## ✨ What is it?

Crania (project name *OsuMania*) is a free, fan-made vertical-scrolling rhythm game for the desktop. Notes fall down
your lanes, you hit them on the beat, and every hit is judged from **MARVELOUS** down to **MISS**. Bring your own
songs: drop in `.osz` packs, play standard, taiko or catch maps converted to mania, or open the editor and build a chart
from scratch. It is a single Java program that runs on Windows, macOS and Linux, and it can even be packaged to run
on a computer with no internet.

> Fan-made and free. Not affiliated with or endorsed by ppy Pty Ltd or osu!. The game ships without songs: add your
> own charts (see *Songs and importing .osz* below). Fonts are Poppins under the SIL Open Font License
> (`assets/fonts/OFL.txt`). Version history: `assets/changelog.txt` (also shown in the main menu).

## 🎮 Features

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
- Convertible charts are marked **(converted)**, and your original `.osu` files are never changed.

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
1. Install **Java 17 or newer** (or build `Crania.exe`, which needs nothing).
2. Run `com.osumania.core.Main`, or `gradlew run`.
3. Drag an `.osz` file into the window and pick a song.

---

## Open in Eclipse
With internet: File > Import > Gradle > Existing Gradle Project, pick this folder. Run `com.osumania.core.Main`.
Without internet: see **OFFLINE-LIBS.txt** (run the Gradle task `exportLibs` once, copy the whole folder with `libs/`, import it with
File > Import > General > Existing Projects into Workspace).

## Running on a computer with no internet
The offline computer cannot download libraries, so do not open the source project there.
On a computer that is online, run the Gradle task `makeDist` (Eclipse: Window > Show View > Gradle Tasks >
distribution > makeDist). Copy the folder `build/dist/OsuMania` to the offline computer and double-click
`OsuMania.bat` (`OsuMania.sh` on Linux/macOS; `makeDist` writes both). That computer only needs Java 17+ (or a portable Java folder named `runtime` next to the .bat).

## Songs and importing .osz
`songs/` (next to `src/`) holds your charts. Three ways to add osu! maps:
1. Drag an `.osz` file into the game window.
2. Press **Import** on Song Select or **Import .osz** in the Chart Editor.
3. Drop `.osz` files into `songs/` and start the game (they are imported and moved to `songs/imported/`).

New imports get a pink **NEW** badge on their Song Select card. It goes away when you select or play the song, and **F4** jumps to the next new song. The list of seen songs is `scores/seen-maps.txt` (delete it to start over; the songs you already have are then not new).

## osu! standard maps (convert to mania)
Like osu!, you can play a standard map in mania. `.osz` packs that only hold standard (circles, sliders, spinners) maps are kept and listed, and each one
is turned into a mania chart when the song list loads. The key count (4 to 7) comes from the map's circle size, overall difficulty and how many sliders and spinners it has,
circles go to the lane under their x position, sliders and spinners become hold notes, and quick same-lane repeats are spread out. Speed changes (green lines) change slider length only; they do not change the scroll.
Converted charts show **(converted)** after the difficulty name. This is an approximation of osu!'s converter, so the patterns differ from osu!. Taiko and catch maps are not converted.
The original `.osu` is never changed: **Save** in the editor writes a separate `... [Mania].osu`.

## Hitsounds
Charts use osu! samples from their own folder (e.g. `soft-hitclap.wav`) and fall back to `assets/samples`.

## Fonts
Poppins (SIL Open Font License) in assets/fonts. See assets/fonts/OFL.txt.

## Menu music
The menus play a random song from `songs/` (or the built-in theme when there are none). The logo and a ring around it
move with the music. Song select previews the chart you pick. Music fades out while you play or edit and comes back
afterwards. Turn it off under Settings > Audio.

## Background video
If a chart has a video (osu! maps often do, in the `.osz`), it plays behind the notes. Decoding is done by **ffmpeg**, which now comes with the game:
Gradle downloads it (`org.bytedeco:ffmpeg`) and `makeDist` copies it into `lib/`, so nothing needs installing. It is unpacked once into
`~/.javacpp/cache`. By default only the ffmpeg for the computer running Gradle is included (about 25 MB); for another system use
`gradle makeDist -PffmpegPlatforms=windows-x86_64` (also `linux-x86_64`, `macosx-x86_64`, `macosx-arm64`, comma separated).
A copy in an `ffmpeg/` folder next to the game, or one on the PATH, is used first when present.
If no ffmpeg can be found the game just shows the chart's picture.
Switch it off in Settings > Graphics.

## Scroll speed, BPM and the song timer
**Scroll speed** (Settings > Gameplay, or F3 / F4 while playing in steps of 0.1x) runs from **0.25x** (slowest) through **1.00x** (the normal speed) to **7.00x** (the fastest). Speeds saved by older versions keep the same on-screen speed.
**BPM and scroll speed**: the BPM the song spends the longest at scrolls at exactly your scroll speed, and only BPM changes inside the song speed things up or slow them down. The Chart Editor's timeline works the same way, so changing a BPM point stretches or squeezes the notes after it, and the notes keep their times.
**Song info** (Settings > Interface): *Timer* puts the song name at the top left with the time under it ("1:23 / 3:45"); *Progress bar* is the thin bar across the top; *Off* shows neither. Practice mode always shows the bar, because its loop and checkpoint marks sit on it.

## Scroll velocity (SV)
Charts can change their scroll speed with green timing lines (osu! maps do this, and so can your own .osu files). Notes then speed up
and slow down while the targets stay put. A red (BPM) line resets the speed to 1.0x, like osu! stable, and the speed is kept between
0.1x and 10x. It only changes how the notes are drawn: hit windows, scores and replays are the same. `songs/Test Beat/` has a chart called **4K SV Test** to try it.

## Chart editor layout
Header: song name, the **Select / Note / Hold** tools in the middle (Note = click for a tap, drag for a hold; Select = click and drag select
only; Hold = drag to make holds), Undo, Redo, Save, Test Play and Exit. Left panel: song card, **Options** (snap, zoom, hit sounds), **Timing & SV** and **Song Setup**. Right panel: **Note Inspector** (selection, totals, mirror, delete, hitsound toggles,
select all) and shortcuts. Footer: play, time, seek bar, snap and zoom. The thin strip on the far right is a note overview; click it to jump.

## Spam sections
For a stretch where the player should mash, pick the **Spam** tool in the Chart Editor (top bar) and drag up the stage to mark it. Notes inside it are replaced (Undo brings them back); right-click a section to remove it. In play, any lane key counts as a press inside the section and nothing has to be on time: when it ends, the presses are judged against the number needed for full marks (9 per second of length, shown in the editor). All presses = MARVELOUS, 85% = PERFECT, 65% = GREAT, 45% = GOOD, 15% = BAD, less = MISS. Auto mashes for you, and replays play back the same way. Sections are saved in a `[SpamSections]` block at the end of the `.osu` (`start,end,need`; `need` 0 = automatic). osu! skips blocks it does not know, so the file still opens there (without the sections).

## Song Setup (editor)
Open it from the left panel. **General**: artist, title, creator, difficulty name, source, tags, background image, background video and its offset.
**Difficulty**: HP Drain Rate, Key Count (1K to 9K; lowering it needs the removed columns to be empty) and Overall Difficulty, each a slider (hold Shift for 0.1 steps).
Approach Rate is greyed out because mania does not use it. **Audio**: default sample set (Normal, Soft, Drum) and sample volume; **Apply to all timing points** writes both to every point.
**Design**: countdown, countdown offset, widescreen support, epilepsy warning and preferred skin. **Advanced**: Special style (N+1). The Design and Advanced options are saved in the `.osu` for osu!; this game does not use them yet.

## Timing window (editor)
In the Chart Editor, **Timing & SV** (left panel) lists every timing point. Move the playhead, press **Add BPM here** or **Add SV here**,
then change its time and value: use the arrows, or click the value and type it (time as `1:23.450`, seconds like `83.45` or milliseconds like `83450`; BPM like `128.5`; SV like `1.5`), Enter applies and Esc cancels. Red lines on the timeline are BPM points, green lines are scroll velocity points. The beat grid,
snapping and measure numbers follow each BPM point. Edit the first point there to change the song's BPM and offset.

## Mods
Song Select > **Mods** (or F1). Left column: Easy, Hard Rock, No Fail, Sudden Death, Perfect, Auto, Key Convert (opens the picker). Right column: Hidden, Fade In,
Flashlight, Mirror, Random, Hold Off, No Release. They last until the game closes. Mods that cannot be combined switch each other off.
Easy and No Fail halve the score, Hold Off, No Release and Key Convert take off 10%, Hard Rock, Hidden and Fade In add 6%, Flashlight adds 12%.
Auto runs are not saved to the leaderboard and have no replay.
**Key Convert** opens a picker with one tile per key count: **Off, 1K, 2K ... 9K** (a little piano on each tile; keys 0-9 also pick a tile). Every chart is then played with that many keys. With fewer keys than the chart, each lane folds onto the lane at the same relative place and a note that would land on a busy lane moves to the nearest free one, or is dropped when every lane is busy, so wide chords get thinner. With more keys, the chart's lanes spread over the new ones and taps step to the lanes next to theirs (0, +1, -1, +2, -2 ...) so the in-between lanes get used; holds stay put, and a 1K chart spreads from the middle lane. It is the same every time, so replays play back the same way. The results screen and the leaderboard still show the original chart. Any picked count takes 10% off the score. Replays made with the old on/off Key Convert still play the old way (5K and up as 4K, 4K as 7K).
Key bindings for every count from 1K to 9K are under Settings > Controls.
**Song speed** (Mods > Song speed, 0.50x to 2.00x) is Half Time / Double Time. The music is time-stretched once in the background (WSOLA), so the pitch stays the same, and the result is kept for restarts. Hit windows count real milliseconds, the score multiplier follows the speed, and the speed is stored in the replay.
**Practice mode** (Song Select > Practice, or F3): `[` and `]` set a loop start and end (`\` clears it), `F7` sets a checkpoint and `F8` goes back to it, `,` and `.` jump 5 s back / forward (Shift: 1 s), `F5` / `F6` change the speed from 0.5x to 2x, `R` goes back to the loop or checkpoint. Nothing is saved and you cannot fail.
**Results > Analysis** (or Tab) shows unstable rate, mean offset, early / late counts and a hit-error graph.

## Replays
A run that makes your top 10 saves a replay in `replays/` (next to `songs/`). In Song Select, click a score in **Local Ranking**
(rows with a small play triangle have a replay) to watch it. On the Results screen **Watch replay** plays the run you just finished,
also a failed one (that one is not saved). In a replay: R restarts, Esc pauses, F3/F4 change the scroll speed.
A replay stores only your key presses plus the mods, lane order, ghost tapping mode (ManiaClassic, CraniaClassic or FNF: timing windows and long note strictness) and audio offset of that run, and plays
them back through the normal judging, so the score comes out the same. If you edit the chart afterwards the replay can differ.
A score that drops out of the top 10 deletes its replay. Old scores from before replays existed simply have none.

## HP and failing
HP starts full. MARVELOUS/PERFECT/GREAT refill a little, GOOD does nothing, BAD and MISS drain it (scaled by the chart's HP Drain value).
At 0 the run fails: no leaderboard entry, grade F. Turn on the **No Fail** mod (Song Select > Mods) to play on. Editor test play never fails.

## Accuracy
osu!mania accuracy: (300 x (MARVELOUS + PERFECT) + 200 x GREAT + 100 x GOOD + 50 x BAD) / (300 x judgements).
All MARVELOUS/PERFECT = 100% = SS. A hold note counts two judgements (head and tail), also when missed.

## Interface
Shared look: header bar with a gradient line, footer bar, glass cards, icons drawn from shapes (no image files).
The pieces live in `ui/` (Theme, Draw, Icons, MenuItem, Button, Toggle, Slider, Stepper, TextField).

## Offline libraries
See OFFLINE-LIBS.txt: run the Gradle task `exportLibs` once to copy every library into `libs/` and rewrite `.classpath` so Eclipse reads them from
there. The project is then a plain Java project that imports and runs with no internet and no Gradle. `makeDist` builds a folder that runs anywhere without Eclipse.
`gradlew reinstall` cleans everything that can be rebuilt (build, bin, libs, native caches; never songs, scores, replays or settings) and fetches the libraries again.

## Watching replays
Click a record on Song Select to watch its replay. **F5 / F6** change the playback rate from 0.25x to 7x (the music is off at any rate except 1x), **F3 / F4** change the scroll speed, **R** restarts, **Esc** pauses.
