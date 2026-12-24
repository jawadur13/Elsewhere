# Contributing to Elsewhere

Thanks for helping. Bug reports from different phones are as useful as code, because this app behaves differently from one phone to the next.

## Before you write code

For a small fix, open a pull request. For anything bigger, [open an issue](https://github.com/jawadur13/Elsewhere/issues/new/choose) first and wait for a yes, so you don't spend time on something that won't be merged.

## What fits

Elsewhere is for testing apps and for privacy. It should stay small and easy to use, and be honest about what it does.

These won't be merged:

- Hiding the fake location from other apps, or getting around their checks
- VPN features, or anything that changes the IP address
- Ads, tracking or accounts
- Changes to the website in `site`. The maintainer looks after that alone. If you spot a mistake on it, open an issue

These need an issue first: a new permission, library or online service, and any change to the in-app updater, signing or the files in `.github`.

## Set up

You need JDK 17, Android SDK platform 35, and a real phone with Android 12 or newer.

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows, use `.\gradlew.bat`. Install the result with:

```
adb install -r --user 0 app/build/outputs/apk/debug/app-debug.apk
```

Your build is signed with your own debug key, so Android won't install it over the official version. Uninstall the official one first. That deletes its saved places, so note them down.

## Code

- Kotlin and Jetpack Compose. Follow the style of the code around yours.
- Put logic that doesn't need Android in `core`, with unit tests.
- Leave out personal data, keys and real locations, in tests too.
- In the app, write the way a friendly person talks: short, plain, no jargon.

## Pull requests

- One change per pull request. Small ones get reviewed sooner.
- Say which phone and Android version you tested on, and what you tried.
- Using AI tools is fine. You still need to understand the code and have tested it yourself.
- The unit tests and build run on every pull request and must pass. The first time you contribute, the maintainer has to start them.

## Who decides

The maintainer, [jawadur13](https://github.com/jawadur13), decides what gets merged and when. Sometimes good work won't fit, and the answer will be no, with a reason. One person looks after this project, so a reply may take a few days.

Only the maintainer publishes releases. Merged changes normally go into a pre-release first. Once that has worked on a few phones, it becomes a full release and the app offers it to everyone.

## Licence

By contributing, you agree that your work is shared under the [MIT License](LICENSE), like the rest of the project.
