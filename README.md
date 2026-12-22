# Partyspiele

Five party games for one phone, passed around the room. Native Android app, fully offline. Available in English, German, Spanish, French, Italian, Polish and Brazilian Portuguese; the language can be changed in the settings.

<p>
  <img src="docs/home.png" width="23%" alt="Home screen with five game cards">
  <img src="docs/imposter.png" width="23%" alt="Card telling a player they are the imposter">
  <img src="docs/pantomime.png" width="23%" alt="Pantomime timer">
  <img src="docs/bombe.png" width="23%" alt="Bombe with a category and a ticking bomb">
</p>

## Games

- **Imposter** – everyone sees the word, except the imposter, who has to bluff. Optional hint word, several imposters and surprise rounds.
- **Pantomime** – pick a term, act it out and beat the timer.
- **Wer würde eher** – "who would be more likely to …" questions with an optional 3-2-1 countdown.
- **Wer bin ich** – hold the phone to your forehead, tilt down for correct and up to skip.
- **Bombe** – name something that fits the category and pass the phone on before it blows up.

There are more than 11,000 words, questions and categories per language. The other languages are translated from the German lists; corrections are welcome. Adult (18+) content is separate, off by default and not part of the F-Droid build.

## Install

Download the APK from the [latest release](https://github.com/JoelDankert/Partyspiele-for-Android/releases/latest). Requires Android 10 or newer.

No network permission, ads, analytics or accounts.

## Build

Requires JDK 17 and the Android SDK (platform 37).

```sh
./gradlew testFullDebugUnitTest assembleFullDebug
```

There are two flavors: `full` and `fdroid`, which leaves out the 18+ lists in `app/src/full/assets`.

Game content is plain text in [`app/src/main/assets`](app/src/main/assets), one folder per language and one entry per line. Unit tests check it for duplicates and format errors.

## Support

If you enjoy the app, you can [buy me a coffee on Ko-fi](https://ko-fi.com/joeldankert).

## License

Code: Apache License 2.0, see [LICENSE](LICENSE). Sounds (CC0) and the typeface (SIL OFL 1.1) are credited in [NOTICE](NOTICE).
