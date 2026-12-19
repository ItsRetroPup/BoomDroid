# Launching a profile from another app

BoomDroid can start a profile straight from a frontend (ES-DE, Daijishō, Pegasus, Beacon and so on).
It skips the home screen, starts the game, and when you quit the game you land back in the frontend.

A profile is found by its **id** or its **name** (capitals don't matter). Names can change, ids never do.

## 1. An Intent

- Action: `io.github.itsretropup.boomdroid.action.PLAY`
- Text extra: `profile` = the profile's name or id
- Component: `io.github.itsretropup.boomdroid/.MainActivity`

Test it from a computer:

```
adb shell am start -a io.github.itsretropup.boomdroid.action.PLAY --es profile "Brutal Doom" io.github.itsretropup.boomdroid/.MainActivity
```

## 2. A link

`boomdroid://play/Brutal%20Doom` (the name or id after `play/`).

```
adb shell am start -a android.intent.action.VIEW -d "boomdroid://play/Brutal%20Doom"
```

## 3. Shortcut files (for frontends that list games from files)

BoomDroid keeps one tiny file per profile in the BoomDroid folder's `shortcuts/` folder, e.g.
`shortcuts/Brutal Doom.boomdroid`. They are rewritten whenever profiles change, and files for deleted or
renamed profiles are removed. Point the frontend's ROM folder at `shortcuts/`, with `.boomdroid` as the
extension, and launch with BoomDroid as the emulator/app, passing the file as the game.

You can also have BoomDroid write the shortcuts straight into your frontend's own game folder
(for example `ROMs/boomdroid`): Settings → Shortcuts folder. BoomDroid only ever writes and
removes `.boomdroid` files there, so anything else in that folder is left alone. When you switch
folders, the shortcuts in the old one are removed.

In ES-DE, a custom system can launch BoomDroid with the shortcut as an Intent extra:
`%ACTION%=io.github.itsretropup.boomdroid.action.PLAY %EXTRA_profile%=%ROM%`
(BoomDroid reads the file's id, or falls back to the file name).
