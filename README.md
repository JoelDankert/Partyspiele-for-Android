# Partyspiele

Eight party games for one phone, passed around the room. Native Android app, fully offline. Play in English, German or Italian, including the cards and Werewolf narrator.

<p>
  <img src="docs/home.png" width="23%" alt="Home screen with one coloured card per game">
  <img src="docs/imposter.png" width="23%" alt="Traitor game setup">
  <img src="docs/wellenlaenge.png" width="23%" alt="Fine Tuning dial with the revealed target">
  <img src="docs/wortverbot.png" width="23%" alt="Word card with five forbidden words">
</p>

## Games

- **Traitor** – everyone sees the word, except the traitor, who has to bluff. Optional hint word, several traitors and surprise rounds.
- **Werwolf** – the phone deals the roles and leads through the night, with a narrator voice or lines to read aloud.
- **Pantomime** – act out terms, in teams or just for fun, against a timer or a stopwatch.
- **Wortverbot** – explain a word without saying any of the five forbidden ones.
- **Wer bin ich** – hold the phone to your forehead, tilt down for correct and up to skip.
- **Wer würde eher** – "who would be more likely to …" questions with an optional 3-2-1 countdown.
- **Fine Tuning** – give one clue and turn the needle to the right spot on the scale.
- **Bombe** – name something that fits the category and pass the phone on before it blows up.

Adult (18+) content is separate and not part of the F-Droid build.

## Install

Download the APK from the [latest release](https://github.com/JoelDankert/Partyspiele-for-Android/releases/latest). Requires Android 10 or newer.

No network permission, ads, analytics or accounts.

## Build

Requires JDK 17 and the Android SDK (platform 37).

```sh
./gradlew testFullDebugUnitTest assembleFullDebug
```

There are two flavors: `full` and `fdroid`, which leaves out the 18+ lists. Game logic, translations, and CC0 narrator voices are shared.

Game content is plain text in [`app/src/main/assets`](app/src/main/assets), one entry per line. Unit tests check it for duplicates and format errors.

## Support

If you enjoy the app, you can [buy me a coffee on Ko-fi](https://ko-fi.com/joeldankert).

## License

Code: Apache License 2.0, see [LICENSE](LICENSE). Sounds (CC0), narrator voices and the typeface (SIL OFL 1.1) are credited in [NOTICE](NOTICE).
