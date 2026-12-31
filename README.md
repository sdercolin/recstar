# RecStar

Select Language: [English](README.md) | [简体中文](README-zhCN.md) | [日本語](README-ja.md) | [한국어](README-ko.md) | [Русский](README-ru.md)

An UTAU style reclist (recording list) recorder application for Desktop/iOS/Android.

![platforms.png](readme_images/platforms.png)

## Features

- Manage recording sessions with individual settings (reclist, guide BGM, etc.)
- Manage reclists with corresponding comment files
- Continuous recording with a guide BGM
- Automation actions (e.g. auto listen back after recording)
- Configurable sample rate and bit depth
- (only on Desktop) Selectable audio input/output devices
- Auto encoding detection when loading text files
- Adaptive UI layout for landscape and portrait modes
- Light and dark themes
- Multi-language support (English, Japanese, Chinese, Korean)

## Download

See the [releases page](https://github.com/sdercolin/recstar/releases) for the latest version.

### Desktop

- Windows: `~win64.zip`
- macOS (Apple Silicon): `~mac-arm64.dmg`
- Ubuntu: `~amd64.deb`

For other types of Linux os, please try building it by yourself.

### Android

#### APK

Attached in the release page.

#### Play Store

Search `RecStar` in the Play Store, or use the following link:
https://play.google.com/store/apps/details?id=com.sdercolin.recstar

### iOS

Search `RecStar` in the App Store.

## Getting started

1. Prepare UTAU reclists that fit your needs. The reclists used in the screenshots are
   from [巽式連続音録音リスト](https://tatsu3.hateblo.jp/entry/ar426004).
2. Click the "+" button to create a new session.
3. Click the "..." button to import a reclist. If you need to import an OREMO-style comment file, please import it
   together with the reclist (a dialog will pop up to ask you to select the comment file).
4. Click the imported item, and the session will be created.
5. (Optional) If you want to use a guide BGM, click the music note button to import and select a BGM file. An
   OREMO-style BGM config file can be imported as well for continuous recording and trimming.
   Note: On Desktop, the config file should be in the same directory as the BGM file, and named
   as `<same_name_with_the_guide_bgm_file>.txt`, to be automatically detected.
6. Click the record button to start recording.
7. Click the audio graph to listen back to the recorded files.
8. After recording, click the "..." button and select "Export" or "Open Directory" to access the recorded files.

## Feedback

If you have any feedback, please join our [Discord Server](https://discord.gg/TyEcQ6P73y) and find the #recstar channel,
or open an issue in this repository.

Please provide the info from "Settings" -> "About" -> "Copy Device Info" and relevant screenshots when reporting issues.

If you are using the desktop version, please also provide the log files located in the `logs` directory under the app
directory (you can open it with window menu "Help" -> "Open App Directory" in the app).

## Getting started with development

RecStar is built with [Compose Multiplatform](https://github.com/JetBrains/compose-jb).

See the [README of the project template](README-compose.md) for instructions on how to get started.

<details>
<summary>Other recommended settings</summary>

1. Install the `Kotlin KDoc Formatter` plugin, and use the following settings:
   [![KDoc Formatter settings](readme_images/kdoc_settings.png)](readme_images/kdoc_settings.png)
2. Run `./gradlew addKtlintFormatGitPreCommitHook` once to add a pre-commit hook that will automatically format your
   code before committing.
3. If in string definition files (e.g. [StringsEnglish.kt](shared/src/commonMain/kotlin/ui/string/StringEnglish.kt)), if
   the formatter of your Android Studio is always turning the wildcard imports into single imports, adjust the settings
   to allow wildcard imports on package `ui.string`.

</details>

## Credits

Logo designed by InochiPM.

## Recorder spectrogram

Drag the thin handle between the waveform and spectrogram to resize them. Choose Settings → View → Reset Spectrogram Divider to restore the original split without changing your palette. Open Settings → View → Spectrogram Colors to choose a palette or turn analysis off. The plot defaults to 0–10 kHz. The recording and playback views share a timeline.

Under Settings → View → Advanced Spectrogram Options, adjust points per pixel, FFT hop and window sizes, window function, mel step, frequency ceiling, intensity range and alpha contrast. Set the mel step to 0 for a linear frequency axis. The frequency ceiling is limited to half the sample rate. Smaller hops and larger windows increase CPU use. Choose Reset defaults and then Apply to restore the analysis settings while keeping the palette and divider position.

On desktop, open Help → Open App Directory. Add custom vLabeler palette JSON files to `spectrogram-palettes`, then reopen the color selector. Give each palette a unique name. Use RGB or ARGB hex values with an initial weight of zero and positive weights for subsequent transitions. For example, save the following as `Ember.json`.

```json
{
  "name": "Ember",
  "items": [
    {"color": "#100E25", "weight": 0},
    {"color": "#B64242", "weight": 3},
    {"color": "#FFEDB5", "weight": 1}
  ]
}
```

The Inferno, Magma, Plasma and Viridis palette data was adapted from
[vLabeler](https://github.com/sdercolin/vlabeler/tree/main/src/jvmMain/resources/palette)
by sdercolin and contributors under Apache 2.0.
