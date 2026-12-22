package com.jesuslcorominas.teamflowmanager.domain.config

/**
 * Remotely controlled feature switches.
 *
 * Implementations read from a remote source (Firebase Remote Config on Android) with a local
 * default, so a feature can be turned on or off without shipping a new build. Values are read
 * synchronously from the last activated snapshot: a change published remotely reaches the app on
 * the next fetch, not instantly.
 *
 * No feature is behind a flag at the moment.
 */
interface FeatureFlags
