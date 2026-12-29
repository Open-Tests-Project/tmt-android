package com.zsimolabs.tmt.core

/**
 * The app's measurement version: a whole number saved with every session
 * (`environment.measurementVersion`) and raised by one only when a change
 * touches what is measured: the timing, what is shown during a sheet and
 * where, the procedure, how a touch is taken. Sessions of this app with one
 * number were measured in the same way, whatever the app's version.
 *
 * The number is not changed by hand. `measurement.json` in the top folder
 * names the files that measure and has the log of the numbers, and
 * `python3 scripts/measurement.py update --raise "What changed."` writes
 * the next one here.
 */
const val MEASUREMENT_VERSION = 1
