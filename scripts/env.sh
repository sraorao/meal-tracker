# Source this file before building:  source scripts/env.sh
# Points the build at the JDK in the "meal-tracker" conda env and the Android SDK.
# Override either by exporting JAVA_HOME / ANDROID_HOME before sourcing.
export JAVA_HOME="${MEAL_TRACKER_JAVA_HOME:-$HOME/mambaforge/envs/meal-tracker/lib/jvm}"
[[ -x "$JAVA_HOME/bin/javac" ]] || export JAVA_HOME="$HOME/mambaforge/envs/meal-tracker"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
if [[ ! -x "$JAVA_HOME/bin/javac" ]]; then
  echo "No JDK found. Create it with: mamba create -n meal-tracker -c conda-forge openjdk=21" >&2
fi
