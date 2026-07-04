#!/usr/bin/env zsh

set -euo pipefail

source "$HOME/.zprofile"

echo "JAVA_HOME=$JAVA_HOME"
java -version
echo

echo "ANDROID_HOME=$ANDROID_HOME"
adb version
echo

sdkmanager --list_installed
