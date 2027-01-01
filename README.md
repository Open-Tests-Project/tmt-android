# Trail making for Android

[![Tests](https://github.com/Open-Tests-Project/tmt-android/actions/workflows/tests.yml/badge.svg)](https://github.com/Open-Tests-Project/tmt-android/actions/workflows/tests.yml)
[![Quality gate status](https://sonarcloud.io/api/project_badges/measure?project=Open-Tests-Project_tmt-android&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Open-Tests-Project_tmt-android)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Open-Tests-Project_tmt-android&metric=coverage)](https://sonarcloud.io/summary/new_code?id=Open-Tests-Project_tmt-android)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A trail-making test for Android, written again in Kotlin: circles to connect
in order, first numbers (part A), then numbers and letters in turn (part B).
It is the Android side of the
[iOS app](https://github.com/Open-Tests-Project/tmt-ios) and is held to the
same shared files, so that a session from one can be set beside a session
from the other.

There are two parts. The core makes the sheets, decides what each touch
means, turns a session into saved research data and writes what a
researcher exports. The app is the screens around it: the full test with 25
circles and a short form with 13 larger ones for a phone, answered by
drawing a line or by touching each circle, with a finger or a stylus, in
English and Italian. Version 2.0.0 is on
[Google Play](https://play.google.com/store/apps/details?id=com.zsimo.trailmakingtest)
since 27 December 2026, after a trial on a real phone, and updates the
earlier app there.

What each version brings, and the commit it was built from, is on the
[Releases](https://github.com/Open-Tests-Project/tmt-android/releases) page, made from the files in
[`releases/`](releases/).

The earlier app (version 1.4, package `com.zsimo.trailmakingtest`) is in
this repository's history, at the commit `0f64a1b`: `git checkout 0f64a1b`
shows it. Nothing of its code is in the files here now. The licence in this
folder covers the code written here in 2026. It says nothing about the
earlier app, whose About page names CC BY-ND 3.0 and which has no licence
file.

## What is here

`tmtcore/` is plain Kotlin with no Android in it, so its tests run on a
computer, with no device and no emulator.

| File | What it does |
|---|---|
| `TrailDefinition.kt` | A test file (`open-tests/trail-definition`, version 1): its parts, the series the labels come from, the sheet's shape, the texts, and everything that can be wrong with it |
| `Problem.kt` | A problem: its code and values, the same on every platform, and a sentence in English |
| `SheetGenerator.kt` | Makes a sheet from a seed, by the method `untangle-2`: where the circles are and in which order the trail visits them |
| `TrailSheet.kt` | One sheet as it is shown and saved, and the sheets of a session in order |
| `TrailRun.kt` | One sheet being worked on: takes the taps or the drawn line with their times, and decides what is reached, what is a mistake, when the time is up |
| `Measurement.kt` | The app's measurement version, a number saved with every session: see below |
| `TrailSessionRecord.kt` | A session as research data (`open-tests/trail-session`, version 1): the JSON file, the sessions table and the targets table |
| `SessionArchive.kt` | Keeps saved sessions in a folder, one file each, and reads them back newest first |
| `SessionExport.kt` | What a researcher takes away: which saved sessions a selection holds, and the one zip of their tables, with a first file that says what the export is. The zip is written here byte by byte |
| `Kit.kt`, `Strict.kt`, `Folder.kt` | The random generator, time stamps, how a number is written in a table, reading a value only as the kind it is, writing a file whole |

`tmtcore/SPEC.md` describes the test file, the sheets, what a touch means and
what is saved. It is the shared description, the same for every platform.

## The app

`app/` is the Android app: Jetpack Compose, with Material's own controls.
It follows the iOS app screen by screen, and holds no colour and no size of
the sheet of its own. They come from the project's tokens file,
`app/src/main/assets/design/open-tests.tokens.json`, a shared file like the
test files: trail making's green for what can be pressed, and the colours
and line widths of the sheet. The colours of the wallpaper (Material's
dynamic colour) are not used, so that two phones look alike.

| File | What it does |
|---|---|
| `MainActivity.kt` | Starts the app and holds its screens, one on top of the other |
| `Tokens.kt`, `Theme.kt` | Read the tokens file and turn it into Material's colours |
| `Strings.kt` | The app's own texts in English and Italian: those of the iOS app, copied by `scripts/copy_texts.py` and not edited here. The four texts of the time point are the IAT's, kept in that script until the iOS app has them at the commit it copies from. A test's texts are in its file |
| `Models.kt` | Which test is chosen; how a session is answered; research mode, the saved sessions and their export |
| `SessionModel.kt` | One session from the first instructions to the end: which page is showing, the sheets done, what interrupted them, and the record that is saved |
| `SheetController.kt` | One sheet on screen without the drawing: which touches count, when the sheet appeared, its time limit, what is shown as a mistake |
| `SheetSurface.kt` | Draws the sheet and passes on every touch sample with its time |
| `Device.kt` | Takes the times from the system, plays the sounds and the vibration, and says what a saved session records about the device |
| `SessionScreen.kt`, `Demo.kt` | Instructions with a small moving example, the countdown, the bar above the sheet, and the way out of a session |
| `StartScreen.kt`, `InfoScreen.kt`, `ResultScreen.kt` | The first screen, the page about the test, and the times at the end or a thank-you |
| `Markdown.kt` | The links inside the app's own sentences: `[words](address)` |
| `ProjectLine.kt` | The line "Part of the Open Tests Project" with the project's small picture and a link to the project, at the end of the page about the test and nowhere else: the same words in the same place in every app of the project |
| `SettingsScreen.kt`, `SessionsScreen.kt` | The researcher's screens: settings, saved sessions, one session |
| `ExportScreen.kt` | The export page: which tests, which time points, which days; then the share sheet |

**The two tests.** A phone starts with the short form and a screen of 600 dp
or more across its shorter side with the full test; the settings choose,
and the choice is remembered. They are two tests: their times cannot be
compared, and every saved session says which it was.

**The time point.** In research mode the settings have a field for a label
that says when in a study the sessions take place ("before", "after", "2").
It is kept until it is changed, the start screen shows it under the words
"Research mode", and every session started while it is set is saved with it
(`timePoint`), without spaces around it. The tables have it in the column
`time_point`, a saved session shows it, and the export page offers a choice
of time points when the saved sessions have more than one.

**The measurement version.** Every saved session names the app's version,
which changes for many reasons that leave the measurement alone. So it also
names a second number, `environment.measurementVersion`, in the tables
`measurement_version`: it is raised only when a change touches what is
measured (the timing, what is shown during a sheet and where, the procedure,
how a touch is taken), so sessions of this app with one number were measured
in the same way. The number is 1 from version 2.0.1; a session saved before
has none. It is this app's own: the same number in the iOS app says nothing
about this one. `measurement.json` names the files that measure, each with
its SHA-256, and has the log of the numbers; the shared repository's README
has the rule.

```sh
python3 scripts/measurement.py check                           # the measuring files are the ones recorded
python3 scripts/measurement.py update                          # one changed, and what is measured did not
python3 scripts/measurement.py update --raise "What changed."  # it did: the next number, in the code and in the log
```

`scripts/test.sh` runs the check, and stops when a measuring file was
changed without one of the two answers. The files that measure are the
sheet generator, the sheet, the run and the test file's reader in the core,
with the random generator; in the app the session, its screens, the sheet's
controller and its drawing, the moving example, what takes the times and
plays the sounds, the two sounds, and the tokens file the sheet's colours
and line widths come from. Not among them: what saves and exports a
session, the settings (each one a session ran with is saved in it), the test
files, which have their own version, and `Strings.kt`, although a few of its
words are shown above a sheet.

**How the times are taken.** Everything is on the clock of
`System.nanoTime()`, and every saved session says in words which of these
its device used.

- A sheet appears at the time of the frame in which it was first drawn.
  From Android 13 that is the time the system expects the frame to reach
  the screen at (`Choreographer.FrameData`); before, the system does not
  say, and it is the start of the frame, which reaches the screen one or
  two frames later.
- A touch has the time of its event, and so has every sample the system
  collected between two events while a line is drawn: in nanoseconds from
  Android 14, in whole milliseconds before.

**Touches.** One touch counts at a time. Once a stylus has touched a sheet,
only the stylus counts for the rest of the session, because the hand that
holds it rests on the screen. A stylus Android reports as one is saved as
`pencil`, the word of the shared format; a mouse as `pointer`; a circle
activated by a screen reader, when answering by touching, as `assistive`.

**While a session runs** the screen is kept on and at its highest refresh
rate, and the system's bars are hidden. With the navigation bar hidden,
Android does not take a stroke that starts at the edge of the screen for
its "back" gesture: on Android 15, with the bar showing, such a stroke was
cut short everywhere but in the lowest 200 dp. The price is Android's own
panel, "Viewing full screen", the first time on a device: it comes up over
the first instructions, where no clock runs, and is closed once. The
system's back does nothing on a sheet; a session is left by the cross in
its bar, after a question. The question, and the app going out of sight,
do not stop a sheet's clock: both are saved with the sheet as
interruptions. From the first instructions to the last sheet the screen is
light on every device. The bar above the sheet keeps its height, and the
sheet its size, whatever the text size; every other screen follows it.

**The size of the sheet.** A saved session gives the size of the window and
of the sheet in dp, and the sheet and a circle in millimetres, worked out
from the pixels per inch the device reports. That figure is the device's
own and is wrong on some models: the basis is saved with it
(`device-type`).

**Sounds and vibration** are off until the settings ask for them. The two
sounds are the iOS app's, byte for byte: two plain tones, shared files
from `trail-making/sounds` of the shared repository, where the script that
makes them is kept. They play at the volume of music and videos. The
vibration is the one Android gives for something refused, follows the
device's own setting for touch feedback, and needs no permission.

**What it keeps to itself.** The app asks the system for no permission, so
it cannot use the network. Saved sessions are in the part of its storage
that Android leaves out of every backup, and nothing of the app goes to a
backup or to another device. An export is one zip, written to the app's
cache and handed to the app the researcher picks, and only that file. The
export page is the iOS app's, with the same words: which tests, which
time points, which days. A day is a day of the device's calendar.

**The end of the about page** is the same in every app of the project, in
this order: where the source code is, where to report a problem or offer a
change (an issue or a pull request on GitHub), an address to write to for
someone who does not use GitHub, the line "Part of the Open Tests Project"
with a link to the project, and the app's version. The app opens none of
these itself: a link asks the system for a browser, and the address for the
device's own mail app, which writes and sends the message.

**The icon** is the project's picture of it, `design/icons/trail-making.svg`,
a shared file. `scripts/make_launcher_icon.py` lays it out for Android's
shapes and writes the three drawings in `app/src/main/res/drawable`;
`scripts/test.sh` stops when the drawings are not what the picture gives,
and a test holds their colours to the tokens file.

**Building it** needs the Android SDK with the platform the app compiles
against (37.2 today; the app is built for Android 16, `targetSdk` 36, and
runs from Android 8). `scripts/test.sh` finds a Java in Android Studio's
usual place.

```sh
scripts/test.sh                 # the shared files, the measuring files, the icon, every test, and a debug build
./gradlew :app:installDebug     # onto a connected phone or a running emulator
```

The app's id is `com.zsimo.trailmakingtest`, the earlier app's on Google
Play, so that this one updates it; the iOS app's is `com.zsimolabs.tmt`. A
debug build is `com.zsimo.trailmakingtest.debug`. The version is 2.0.1, code
13: the last of the earlier app is 1.4, code 11, and 2.0.0 is 12. The id is in every saved
session, as the app that made it.

**A build for Google Play** has to be signed with the key of the earlier
app. It is the key the IAT for Android is signed with (read from the
published 1.4: a certificate of August 2011 whose SHA-256 begins `2d357455`
and ends `7bb473`).

```sh
scripts/sign-release.sh /path/to/keystore [alias]     # in your own terminal: it asks for the password
```

builds the release, signs it and prints its certificate, to compare with
the one Google Play has. No key and no password is in this repository, and
`.gitignore` keeps signed builds and keystores out. `store/` holds the texts
and the pictures of the app's page on Google Play, in English and Italian.

The release build is optimised (R8): what is not used is left out and names
are shortened, which Google Play asks for from February 2027. The code goes
from 25 MB to under 3. The unit tests run on the code before that step, so
the release has to be tried by hand: on 26 December 2026, on an emulator,
two whole sessions (the short form by drawing, the full test by touching,
with mistakes and sounds) and their export, which the shared repository's
`scripts/check_zip.py` accepts. Each build writes
`app/build/outputs/mapping/release/mapping.txt`, which turns the short names
of a crash report back into the real ones: it is uploaded to Google Play
with the build it belongs to.

**What an update finds from the earlier app.** That app kept its settings,
and the name and the two times of the last participant, in two files of its
storage that this app neither reads nor deletes. The privacy page says so.

**Tried so far** on an emulator with Android 15, a phone's screen: whole
sessions by drawing and by touching, in English and Italian, light and
dark; a wrong circle either way; the question about stopping answered both
ways; a stopped session; a sheet left alone for its five minutes, which
ended at 300 seconds with "Time is up", with the ten seconds the app was
out of sight saved as an interruption; the saved sessions and one session;
an export, which the shared repository's `scripts/check_zip.py` accepts. Not tried: a
real phone, a tablet, a stylus, a screen reader, the sounds and the
vibration.

```kotlin
val definition = TrailDefinition.bundled("trail-making")
val language = definition.language(listOf("it-IT", "en"))       // "it"
val plan = TrailPlan.create(definition, language)                // a new seed; pass one to have the same sheets again

for (sheet in plan.sheets) {
    val run = TrailRun(sheet, TrailInput.DRAW)
    // Positions are in units of the sheet's width; times are in seconds on
    // one clock: the frame that showed the sheet and the system's own time
    // of each touch.
    run.appeared(frameTime)
    when (run.strokeBegan(SheetPoint(x, y), touchTime, TrailTool.FINGER)) { /* … */ }
    for (outcome in run.strokeMoved(SheetPoint(x, y), touchTime)) {
        when (outcome) {
            is TrailRun.Outcome.Reached -> {}       // mark the circle
            is TrailRun.Outcome.Mistake -> {}       // the line has to go back: run.needsReturn
            TrailRun.Outcome.Finished -> {}         // the sheet is done
            TrailRun.Outcome.TimeRanOut -> {}       // the sheet is over, unfinished
            else -> {}
        }
    }
    run.strokeEnded(touchTime)
}

// When the last sheet is over:
val record = TrailSessionRecord.of(runs, participant, startedAt, finishedAt, test, settings, display, environment)
SessionArchive(folder).save(record)
val table = TrailSessionRecord.sessionsCsv(SessionArchive(folder).loadAll())
```

## Running the tests

```sh
scripts/test.sh
```

It checks the shared files, the measuring files and the launcher icon, runs the tests of the core
and of the app, and builds the debug app. Gradle needs a Java; when none is
set up, the script uses the one inside Android Studio.

`.github/workflows/tests.yml` asks GitHub to run the same script at every
push to the main branch and at every pull request, with the shared
repository fetched next to this one, so that the copies are compared with
the commit `shared.json` records. It keeps the debug build for 14 days, to
put on a phone by hand.

What the tests hold the core to:

- **The shared sheets** (`layout-vectors.json`): 17 sheets worked out by a
  Python implementation written apart from any app. The generator has to
  give exactly the same numbers, not nearly the same: the seed of each
  sheet, the place of every circle, how many sheets were tried, the trail's
  length and how crowded it is. The iOS tests use the same file.
- **The two bundled tests** are read and found sound, and their timed
  sheets have trails inside the band the test asks for.
- **The shared cases** (`definition-cases.json`): 50 test files, 39 to
  refuse and 11 to accept. For each one the core has to find exactly the
  listed problems, by code and by place, and no other. The Swift core finds
  the same ones.
- **The shared touches** (`touch-cases.json`): 42 sheets given by their
  circles, with scripted touches, 334 events in all. To every touch the
  core has to answer what the case says (a circle reached, a mistake, a
  stroke that cannot go on, the time run out), say whether the line has to
  go back, and in the end save for the sheet exactly what the case saves:
  every time and every length to the last digit. What the cases expect was
  worked out by a second implementation of the touch rules, in Python, in
  the shared repository. The Swift core gives the same.
- **The shared saved sessions** (`export/sessions.json`): four sessions and
  the two tables they must give, `sessions.csv` and `targets.csv`. The core
  has to write both byte for byte. The sessions were made on iOS by
  scripted touches; the same script is in `ExportExamplesTest`, and what
  this core records from it has to be the saved sessions, to the last digit
  of every time and every place. Two of the four say how large the app's
  window and the system's text were, two have a time point, and two a
  measurement version.

  ```sh
  TMT_WRITE_EXAMPLES=/some/folder scripts/test.sh
  ```

  writes the sessions and their tables as this core makes them to a folder.
- **The shared selections** (`export/selection-cases.json`): 19 selections
  of those four sessions, by test, by time point and by the instants a
  session started between, each with the sessions it holds. The export itself is one zip;
  `SessionExportTest` reads it back with Java's own reader, and the zip it
  writes with `TMT_WRITE_EXAMPLES` set is the example in the shared
  repository, where a check written in Python reads it and holds its
  tables to the reference.
- **How a number is written in a table.** The shared description rounds
  from the shortest decimal text of a number and half to the even digit
  (620.45 is `620.4`, 620.55 is `620.6`); Java's `String.format` and C each
  round some of these the other way. The core has its own rounding for
  this.
- **The checks of the Swift core's own tests**, written again in Kotlin:
  what a tap and a drawn line mean, the margin around the circle that is
  due, lifting the finger, the time limit, interruptions, the record and
  its tables.

Beyond the tests, the two cores were run side by side once, from outside
both apps: 4,300 sessions of random touches and randomly damaged test files
(about 517,000 touches on about 10,800 sheets, and 1,361 files to refuse).
The Kotlin core and the Swift core (`tmt-ios` at `29987aa`) recorded the
same thing for every one: each outcome, each saved value, both tables, each
problem found. The tools for that run are not kept in this repository.

Then 75 faults were put into the core, one at a time, to see that a test
notices each. 67 made a test fail and 2 made the sheet generator run for
ever. 2 change nothing the core can do. 4 showed gaps: a lift before the
first circle, a time limit under one second, a format that is not text,
and a band for the trail's length that the first sheet meets and the
second does not. Each has a test or a shared case now, and each of the four
faults makes it fail.

Later 71 faults were put into the touch rules alone, with nothing but the
shared touches running. They notice 65. The other six change nothing that
can be seen: a guard that cannot be met, circles that would have to
overlap. Ten of the 65 were noticed only after a case was written for each.

What the tests hold the app to (51 tests, on a computer, with a clock, frames
and settings the tests move by hand):

- **The models**: which test a phone and a larger screen start with; that
  the settings are remembered; that nothing is saved outside research mode;
  the study's sheet number; the export as one zip in a folder emptied of
  earlier ones; the days of the export page as days of the device's
  calendar; the time point, which a session has only in research mode and
  when it is not empty, and which can be switched off on the export page;
  that a session carries the app's measurement version.
- **A session**: its steps; what the instructions say before each sheet;
  the record it saves, with the sizes in millimetres only when the device
  gives a density; that a stopped session keeps the sheet being worked on,
  without the question that stopped it; that the app going out of sight is
  saved with the sheet.
- **A sheet on screen**: one touch at a time, and the stylus taking over
  from the hand; the onset at the time of the first frame; the time limit;
  a wrong circle shown for 0.7 seconds when touching and until the line is
  back when drawing; every sample of a line; a touch the system takes away;
  a sheet that has gone.
- **The drawing**: where the sheet is on a surface, the moving example, the
  names the app reads from the tokens file, the icon's colours, the three
  colours of the project's picture beside its line.
- **The end of the about page**: its four links, in English and Italian,
  and that the address to write to is shown as it is.

The screens themselves have no tests of their own yet: they were driven by
hand and by a script on an emulator (see "The app").

## Shared files

The test files, the vectors, the cases, the examples and the description are
not written here, and neither are the app's tokens file, the picture of its
icon and its two sounds. They are copies taken from one commit of
[`open-tests-spec`](https://github.com/Open-Tests-Project/open-tests-spec),
the repository both platforms take them from, and `shared.json` records the
commit and the hash of each file.

```sh
python3 scripts/shared_files.py check     # the copies are the recorded ones
python3 scripts/shared_files.py update    # take them again from the shared repository
```

A change to one of them is made in the shared repository first.

## Where the content comes from

The code of the core, of the app and of their tests was written for this
project, following the iOS app, and is under the MIT licence (`LICENSE`).
The app's own texts are the iOS app's. Its two sounds are plain tones made
for the project by a script in the shared repository: no recording and no
sample.
Its icon and its colours come from the shared repository, drawn there for
the project.
The two test files say where their content comes from and under which
licence their texts are (`sources` and `license` in each file): the method
is that of the trail-making test as the research literature describes it;
no sheet, instruction text or norm of any published edition is used. The
Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`) is generated by
Gradle and is under the Apache License 2.0.

## Privacy page

`docs/privacy.html` is the app's privacy policy, in English and Italian, for
GitHub Pages. It says what the app does: it keeps everything on the device,
asks for no permission, and keeps saved sessions out of Android's backup. The
app has to stay that way, or the page has to change with it. Its effective
date is the day it goes online.

## Not here yet

- **More real devices.** The app has been tried on one phone. A tablet, a
  stylus, a screen reader and the timing on displays of 90 or 120 Hz are
  still to be tried.
- **Measuring the screen.** The millimetres of a saved session come from
  the pixels per inch the device reports, which is wrong on some models. A
  way for the researcher to measure the screen once is planned for later.
- **Leaving a sheet by the notification shade.** The app notes that it is
  out of sight when Android pauses it. Pulling the notification shade over
  a sheet does not pause it, so that is not saved as an interruption; with
  the system's bars hidden it takes two swipes.
- **The words for each problem in Italian**: the sentences are in English
  only, as on iOS.
- **Shared cases of touches.** What a tap or a line means is held to the
  iOS core by the four example sessions and by the tests written again
  here; the shared repository has no list of touches with what each must
  give, as it has for test files.

## Differences from the Swift core

- A run (`TrailRun`) is an object that changes as touches come in. On iOS
  it is a value, and a copy is separate by itself; here `copy()` gives one.
- Reading a test file gives everything that is wrong with it at once. The
  Swift core gives the first problem when it reads, and the whole list when
  asked.
- A problem has a code and values beside its sentence. The Swift core gives
  the sentence only.
- A value that is missing or of the wrong kind is described in the words of
  the Kotlin JSON reader, not in those of the iOS app.
- A session's seed is held in a `Long` and checked to be from 0 to
  4,294,967,295 when a sheet is made; Kotlin's plain whole number is too
  small for it. For the same reason a sheet's generator seed, 64 bits, is a
  `Long` that has to be read as unsigned to compare it with the other
  platforms.
- A saved session is written as JSON with its fields in the order of the
  code and not in that of the alphabet, and a whole number that is a time
  is written as `1500.0`. The content is the same, and each app reads the
  other's file.
- A saved session that cannot be read gives one error with the reader's
  words; the Swift core passes on the error of its own JSON reader.
- Deleting all saved sessions removes every session the archive lists,
  whatever its file is called. The Swift core removes the files named by
  the ids of those sessions.
- Times are given in seconds, as on iOS, and not in nanoseconds as in the
  Kotlin core of the IAT. The moment a line enters a circle is worked out
  between two samples of the finger, and the shared examples need the same
  number to the last digit on every platform, which the same arithmetic on
  the same numbers gives. An Android app turns the system's time of a touch
  into seconds before it passes it on.
