OsuMania - offline copy
=======================

Windows : double-click  OsuMania.bat
          (if nothing opens, double-click  "OsuMania (show errors).bat"  and read the message)
Linux / macOS : run  ./OsuMania.sh

What this computer needs
------------------------
Java 17 or newer.  Either:
  A) install Java (a "JRE" or "JDK", for example Eclipse Temurin 17 or 21), or
  B) copy a portable Java folder next to this file and name it  runtime
     (so that  runtime\bin\javaw.exe  exists). Then Java does not need to be installed.

Your files
----------
songs\   put your songs here (.osz files, or folders with .osu + audio).
         You can also drag .osz files onto the game window.
Settings and scores are saved in your user folder, not here.

Background videos (optional)
----------------------------
Charts with a video play behind the notes. ffmpeg is already included in the lib folder, nothing to install.
(To use your own ffmpeg instead, put  ffmpeg.exe  or  ffmpeg  in a folder named  ffmpeg  next to this file.)
