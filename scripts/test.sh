#!/bin/sh
# Checks the shared files and the launcher icon, runs the tests of the core
# and of the app, and builds the app.
set -e
cd "$(dirname "$0")/.."
# The files taken from the shared repository are the ones shared.json records.
python3 scripts/shared_files.py check
# The launcher icon is what the project's picture of it gives.
python3 scripts/make_launcher_icon.py --check
# Gradle needs a Java. When none is set up, use the one inside Android Studio.
if [ -z "$JAVA_HOME" ] && ! /usr/libexec/java_home >/dev/null 2>&1; then
    studio="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    if [ -d "$studio" ]; then
        export JAVA_HOME="$studio"
    fi
fi
# The app needs the Android SDK. When nothing says where it is, use Android Studio's.
if [ -z "$ANDROID_HOME" ] && [ ! -f local.properties ] && [ -d "$HOME/Library/Android/sdk" ]; then
    export ANDROID_HOME="$HOME/Library/Android/sdk"
fi
./gradlew :tmtcore:test :app:testDebugUnitTest :app:assembleDebug "$@"
