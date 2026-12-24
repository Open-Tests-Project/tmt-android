# Trail making for Android

A trail-making test for Android, written again in Kotlin: circles to connect
in order, first numbers (part A), then numbers and letters in turn (part B).
It is the Android side of the
[iOS app](https://github.com/Open-Tests-Project/tmt-ios) and is held to the
same shared files, so that a session from one can be set beside a session
from the other.

**So far there is the core only.** There is no app to install yet: no
screens. The core makes the sheets, decides what each touch means, turns a
session into saved research data and writes the two tables a researcher
exports.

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
| `TrailSessionRecord.kt` | A session as research data (`open-tests/trail-session`, version 1): the JSON file, the sessions table and the targets table |
| `SessionArchive.kt` | Keeps saved sessions in a folder, one file each, and reads them back newest first |
| `SessionExport.kt` | What a researcher takes away: which saved sessions a selection holds, and the one zip of their tables, with a first file that says what the export is. The zip is written here byte by byte |
| `Kit.kt`, `Strict.kt`, `Folder.kt` | The random generator, time stamps, how a number is written in a table, reading a value only as the kind it is, writing a file whole |

`tmtcore/SPEC.md` describes the test file, the sheets, what a touch means and
what is saved. It is the shared description, the same for every platform.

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

It checks the shared files and then runs `./gradlew test`. Gradle needs a
Java; when none is set up, the script uses the one inside Android Studio.

`.github/workflows/tests.yml` asks GitHub to run the same script at every
push to the main branch and at every pull request, with the shared
repository fetched next to this one, so that the copies are compared with
the commit `shared.json` records.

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
  window and the system's text were.

  ```sh
  TMT_WRITE_EXAMPLES=/some/folder scripts/test.sh
  ```

  writes the sessions and their tables as this core makes them to a folder.
- **The shared selections** (`export/selection-cases.json`): 12 selections
  of those four sessions, by test and by the instants a session started
  between, each with the sessions it holds. The export itself is one zip;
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

## Shared files

The test files, the vectors, the cases, the examples and the description are
not written here. They are copies taken from one commit of
[`open-tests-spec`](https://github.com/Open-Tests-Project/open-tests-spec),
the repository both platforms take them from, and `shared.json` records the
commit and the hash of each file.

```sh
python3 scripts/shared_files.py check     # the copies are the recorded ones
python3 scripts/shared_files.py update    # take them again from the shared repository
```

A change to one of them is made in the shared repository first.

## Where the content comes from

The code of the core and its tests was written for this project, following
the Swift core of the iOS app, and is under the MIT licence (`LICENSE`).
The two test files say where their content comes from and under which
licence their texts are (`sources` and `license` in each file): the method
is that of the trail-making test as the research literature describes it;
no sheet, instruction text or norm of any published edition is used. The
Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`) is generated by
Gradle and is under the Apache License 2.0.

## Not here yet

- **The app**: screens, drawing the sheet, timing on a real display, sounds
  and vibration, the languages of the device.
- **Reading the size of the window and of the text from the device.** A
  saved session can hold both (`windowWidth`, `windowHeight`, `textScale`
  in its `environment`); the core stores what it is given. The app has to
  give the size of its window in dp when the session starts, and the
  system's font scale to two decimals.
- **Reading the screen's density from the device.** The app has to give
  the core how many dp make an inch (the pixels per inch the device
  reports, divided by its pixels per dp) with the basis `device-type`,
  which on Android means the device's own figure. That figure is wrong on
  some models; a way for the researcher to measure the screen once is
  planned for later. The other words written for iOS are settled as well: a
  stylus Android reports as one is saved as `pencil`, and the sizes named
  in points hold dp.
- **Where the saved sessions are kept**, and sharing what is exported: the
  core keeps them in the folder it is given, and writes nowhere else. The
  app has to give it a folder inside its own storage, keep it out of
  Android's backup, and hand the zip of `SessionExport` to the system's
  share sheet: turn the days a researcher picks into the two instants of a
  selection, in the device's time zone, write the zip to its cache, and
  share it through a `FileProvider`. The core sends nothing.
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
