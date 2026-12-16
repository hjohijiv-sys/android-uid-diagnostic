# Android UID Diagnostic

A small, temporary Android diagnostic app for validating cross-user PackageManager behavior on Android 12.

## Purpose

The app runs as an ordinary application process (not root), reports its UID/userId/appId, and probes PackageManager visibility across Android users. It is separate from AppList Hider and does not modify system state.

## Test setup

1. Build and install the APK in the Guest user (and, when instructed, Owner).
2. Grant `android.permission.INTERACT_ACROSS_USERS` to the app in the test user if Android permits it.
3. Enable AppList Hider for the diagnostic app in Vector.
4. Run the cross-user probes and share the on-screen report/logcat output.

The app requests `QUERY_ALL_PACKAGES` and `INTERACT_ACROSS_USERS`. It does not request root, write system settings, or change package state.

## Build

GitHub Actions builds a debug APK using the Android Gradle Plugin.