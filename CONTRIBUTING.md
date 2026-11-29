# CONTRIBUTING

This project welcomes contributions.

When raising a problem, we recommend that you first create an issue and then create a PR.

The issue should include the build version where the problem occurred, the steps to reproduce the issue, and the reproduction rate.

## Tech Stack

See [steering files](./doc/steering).

## Development environment

Every tool, including the JDK and the Android SDK, comes from the [Nix](https://nixos.org/) flake.
Nix must be installed with the `nix-command` and `flakes` features enabled.

```console
nix develop
```

[direnv](https://direnv.net/) can load the same shell through `.envrc` instead, after `direnv allow`.
Entering the shell also installs the git hooks, which run gitleaks and treefmt before a push.

The Android SDK also comes from the flake, which exports `ANDROID_HOME` and `ANDROID_SDK_ROOT`.
A `sdk.dir` line in `local.properties` takes precedence over them, so remove it to build against the flake's SDK.

The commands below assume the dev shell.

## Build

```console
./gradlew :app:assembleDebug
```

## Checks

```console
# Unit tests
./gradlew :app:test

# Lint and static analysis
./gradlew :app:lint :app:detekt

# Formatting, GitHub Actions lint, Renovate config and Git hooks
nix flake check
```

## Formatting

```console
nix fmt
```

## Bump versionCode

```console
nix run .#version-up
```

## Design

Design files are managed under `doc/design.pen`.

When making changes related to UI or design, it is recommended to update the corresponding `.pen` file as well to keep the design and implementation in sync.
