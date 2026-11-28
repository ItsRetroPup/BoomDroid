# Milestone 3 walkthrough: controls in game

Milestone 3 adds BoomDroid's own layers on top of the running game: the **in-game menu** and the
**touch controls**. The controller layout itself carried over from milestone 2. The only
change is that Select now belongs to BoomDroid.

## What to try on the Thor

1. Start any Freedoom pin from Home.
2. Hold **Select** and press **Start**. The game freezes behind a dark panel with the menu on the
   left and the controls for this engine on the right.
3. Move with the D-pad, press **A** to choose, **B** to resume.
   - **Quick save** closes the menu and saves. UZDoom saves straight away into rotating
     quick-save slots. Chocolate Doom behaves like the 1993 game: the first time it asks which
     slot to use, and after that it asks "quicksave over...?" (**A** or **Y** says yes).
   - **Load a save** opens the game's load menu.
   - **Show touch controls** puts the on-screen pad over the game, so you can try it with the
     Thor's controller connected. Select again opens the menu to hide them.
   - **Quit to Home** saves the engine's settings and takes you back to the launcher.
4. On a phone with no controller, the touch controls appear on their own. The **Select** touch
   button opens the menu.

## The pieces

- **engine/EngineActivity.kt** now layers two views over SDL's game surface with
  `addContentView`: the touch controls, then the menu. It also catches buttons before SDL
  does (`dispatchKeyEvent`). Select is kept back from the game, and Start pressed while
  Select is held opens the menu instead of the game's own.
- **Pausing:** opening the menu calls SDL's `nativePause()`. That's what SDL itself does when
  you leave the app, so the game's thread stops at its next frame and the sound pauses.
  `nativeResume()` wakes it when you close the menu. They always come in pairs.
  Pausing also makes SDL switch full screen off, which brought back Android's status bar.
  **org/libsdl/app/BoomSDLActivity.java** skips that one request while the menu is open. It's
  Java in SDL's package because the method it overrides is only visible there.
- **Quick save and load** "press" the keyboard keys F6 and F3 inside the game with
  `onNativeKeyDown` / `onNativeKeyUp`. Both engines already use those keys for that, so no
  engine code changes were needed.
- **Quit to Home** sends SDL's quit event, the same one a PC window's close button sends.
  UZDoom saves and exits on it. Chocolate Doom would ask "are you sure?", so
  `boomdroid_input.c` catches the event and quits straight away, saving its settings.
- **engine/InGameMenu.kt**: the menu, built from plain Android Views because SDL's screen
  isn't a Compose screen. It keeps its own cursor instead of using Android's focus: on the game
  screen Android stays in "touch mode", where the D-pad doesn't move focus, so in the first
  build every press fell through to the game. Now EngineActivity hands each press straight to
  the menu while it's open, and nothing reaches the game. Sizes are in design units (screen height / 720), so it matches the
  approved mock-up on any screen.
- **engine/TouchControls.kt** plus **org/libsdl/app/TouchPad\*.java**: the touch pad from the
  old build. Every touch becomes a button or stick on a made-up controller that SDL thinks is
  real, so both engines use their normal controller layouts for it. The Java files live in
  SDL's package because the class they extend is only visible there.
- **engine/Controls.kt**: the layout in words, for the menu's Controls panel and the touch
  labels. It's plain Kotlin, so ControlsTest checks it on the computer.
- **engine/UzDoom.kt**: the controller layout is version 2. It unbinds Select (UZDoom put the
  automap there too) and is re-applied once for everyone.
