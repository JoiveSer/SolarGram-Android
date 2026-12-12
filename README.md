# SolarGram for Android

An unofficial Telegram client: ghost mode, saved deleted and edited messages, filters, translators and more.
The same family as [SolarGram for Windows](https://github.com/JoiveSer/SolarGram) and [SolarGram for iOS](https://github.com/JoiveSer/SolarGram-iOS).

Based on [NagramX](https://github.com/risin42/NagramX) 12.10.0, commit `2db685af00a4352c877ecf96474cbf0494284715`
(archived by its author in August 2026), which is based on the official Telegram for Android.

Changed compared with NagramX: name and icon, no crash reporting, no remote configuration or updates from the NagramX
channel, no bundled Firebase, Google Maps or signing keys, and no fallback to the official app's API ID.

## Build

GitHub Actions, "SolarGram Android": run it by hand. Repository secrets (Settings, Secrets and variables, Actions):

| Secret | Needed for |
| --- | --- |
| `TELEGRAM_API_ID`, `TELEGRAM_API_HASH` (or `TDESKTOP_API_ID`, `TDESKTOP_API_HASH`, as in SolarGram for Windows) | Logging in. Get yours at <https://my.telegram.org>. Without them the app builds but cannot log in. |
| `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Optional permanent signing key. Without it every build gets a temporary key, so a new build does not install over an old one. |

For push through Google add your own Firebase `google-services.json` to `TMessagesProj/`. Without it the app keeps its
own background connection.

## Credits

- [NagramX](https://github.com/risin42/NagramX)
- [Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android)
- [AyuGram](https://github.com/AyuGram/AyuGram4A)
- [Partisan Telegram / Vartagram](https://github.com/wrwrabbit/tdesktop)
- [SereinGram](https://github.com/eltavine/SereinGram)
- [Ghostgram](https://github.com/ichmagmaus111/GhostgramPC)
- [LuxuryGram](https://github.com/GofMan5/LuxuryGram)
- [Kotatogram](https://github.com/kotatogram/kotatogram-desktop)
- [entinyGram / Donutgram](https://github.com/entaytion/entinyGram)
- [64Gram / NFGram](https://github.com/TDesktop-x64/tdesktop)
- [decoder-dev/Telegram-iOS](https://github.com/decoder-dev/Telegram-iOS)
- [Nagram](https://github.com/NextAlone/Nagram)
- [NekoX](https://github.com/NekoX-Dev/NekoX)
- [Nekogram](https://github.com/Nekogram/Nekogram)
- [Cherrygram](https://github.com/arsLan4k1390/Cherrygram)
- [exteraGram](https://github.com/exteraSquad/exteraGram)
- [NotSoAndroidAyuGram](https://github.com/Dr4iv3rNope/NotSoAndroidAyuGram)
- [Nullgram](https://github.com/qwq233/Nullgram)

Thanks to all of these authors. Licence: GPL, see [LICENSE](LICENSE).
