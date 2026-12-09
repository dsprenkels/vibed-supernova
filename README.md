# Supernova

Repository: vibed-supernova (a personal, vibe-coded project).

An Android game for learning to read notes on the grand staff, named after Nova, whose piano it's for. You see a note on the treble or bass staff and tap the key on an on-screen piano. It starts with a few landmark notes, works through both staves, and ends with three ledger lines above and below each staff.

It trains **staff → key** directly. Letters on the keys are optional and fade out as you learn each note.

## Using it

1. Install the APK from the repository's newest release (`v0.1.<build>`). With Obtainium, add this repo as a GitHub source and give Obtainium a GitHub token that can read it, because the repo is private.
2. Tap **Start lesson**. New notes get an intro card first. A lesson is about 20 notes, 2–3 minutes.
3. **Practice** reviews your weakest and overdue notes, costs no hearts and earns one back. **Speed** is a 60-second round.
4. In **Settings** (the gear): letters on keys (fade out, always, never), key sound, daily goal, and the daily reminder.

## How it teaches

The method uses well-established learning principles. Here is where each one shows up:

| Principle | In the app |
|---|---|
| **Landmark reading** | Stage 1 teaches the clef notes (treble G, bass F, middle C), then the Cs. Every other note is introduced, and explained after a mistake, as "one step up from Treble G" or "a skip down from Bass F". You learn to read by distance from a landmark, not by counting lines. |
| **Retrieval practice** | Every question makes you recall the key yourself. Intro cards are the only place a note is shown with its answer. |
| **Spacing** | Each note has a spaced-repetition box (Leitner). A box moves up at most once per lesson, and higher boxes come back after 1, 3, 7, 16 and 35 days. Due notes are mixed into lessons and Practice. |
| **Sharps and flats** | Introduced in key-signature order (F♯ C♯ G♯ D♯ A♯, then B♭ E♭ A♭ D♭ G♭), common spellings only. A new sharp or flat always comes with its plain note in the same lesson (F next to F♯), so you have to look at the sign. The hint says: read it without the sign, then move a half step. Pressing the plain note gets its own hint. Other names (B♭ = A♯) come in the Flats stage, linked to the sharp you already know. The natural sign and "a sign lasts for the bar" come with key signatures, since single notes have no bars. |
| **Key signatures** | Keys in the order of classic adult method books: C, G, F, D, B♭. Each key's first card says why it has its signs (the scale needs them) and gives the trick to recognise it (a half step above the last sharp; the second-to-last flat; F by heart). "Which major key?" is answered by tapping the home note (tonic) in any octave, once in each clef; tapping the last sign instead gets its own hint. Notes under a signature are mixed with the same note without one, so you have to check the signature. Key recognition and chords are separate stages. Not yet: the natural sign. |
| **Chords** | Each key's main chords in the left-hand position of classic adult method books: I, V7 (short form, 5th left out, e.g. B F G in C) and IV (2nd inversion, e.g. C F A), in the bass clef. A Chords stage follows each key's signature stage, so key recognition and chord recognition stay apart. All three chords are first played (exact keys, any order; tap again to let go), then named by tapping the root (letter name), then numbered (I / IV / V7). One intro per chord shows its notes, how the hand moves from the I chord (C stays, E→F, G→A) and how to find the root (top of the 4th gap; in the short V7 the upper note of the 2nd). A right answer links the letter and the number ("F = IV"). After Chords in F, Inversions turns the C, F and G chords around (root position, 1st, 2nd), then a Chord mix. |
| **Minor keys** | Following the method book order (C, G, F, then D minor and A minor), the relative minors of F and C come before D major. "Which minor key?" is answered by its home note; the rule is 3 half steps below the major key with the same signature (F → E → E♭ → D), and answering the major key gets its own hint. The raised 7th (C♯ in D minor, G♯ in A minor) is read next to the plain note, since it is a sign in the music, not in the signature. Chords: i and iv (minor, lower-case numerals) and V7 with the raised 7th, in the same play / name / number order. |
| **Interleaving** | The first lesson starts with three notes, and from stage 2 on about a third of each lesson is earlier notes. The order is random (with few notes, the same one can come twice in a row), so you can't answer by pattern. Mix stages ("Grand staff mix", "Supernova") mix both clefs. |
| **Immediate, informative feedback** | A wrong answer shows the right key in green, your key in red, a faint red note where your key would be on the staff, the note's name, and the landmark hint. The note then comes back 3 and 9 questions later. |
| **Mastery-based progression** | A note counts as learned when you get it right on the first try, and quickly, in two separate lessons. A stage is done (1 star) when all its notes are learned. Stars 2 and 3 need boxes 4 and 5. The next stage unlocks after 1 star. |
| **Desirable difficulty (≈ 80–90%)** | The number of new notes per lesson depends on your recent first-try accuracy: 2 above 90%, 1 above 80%, none below. While a note from the last lesson is still brand new, it is one fewer. |
| **Fluency, not just accuracy** | A right answer only moves a note's box up if it was fast enough (4 s for new notes, 3 s, then 2 s), so reading becomes automatic. Speed rounds train this directly. |
| **Fading scaffolds** | In "Fade out" mode, letters on the keys and small landmark tags on the staff show for a note only until it is learned. |

The research behind this is thin for note reading specifically: there is no agreed best method, and pattern/landmark reading is mostly teaching practice. Spacing and retrieval practice are well supported in general (e.g. Cepeda et al. 2006).

## Game elements

- **XP**: 1 per right answer, +1 if fast (≤ 2.5 s), +10 for finishing a lesson, +5 for a perfect one. Levels at 50, 150, 300, 500, … XP.
- **Daily goal**: 10, 30 or 50 XP.
- **Streak**: days in a row with at least one finished lesson.
- **Hearts**: 5. A mistake in a lesson costs one, at 0 the lesson ends. One heart comes back every 30 minutes, or finish a Practice round.
- **Level map**: 11 stages for the white-key notes; Sharps, Flats and a Black keys mix; then Chords in C, Key of G, Chords in G, Key of F, Chords in F, Inversions, D minor and A minor, Chords in D minor, Chords in A minor, Key of D, Chords in D, Key of B♭, Chords in B♭, a Key signature mix and a Chord mix. More minor keys are on the map as coming soon; they don't block the way. A stage stays open once unlocked, even if you later get an earlier note wrong.
- **Skip ahead**: tap a locked stage for a test of up to 16 notes from every stage before it. About one mistake in eight is allowed (2 of 16). Pass it and everything before counts as learned; notes you missed come back soon.
- **Out of hearts**: the rest of the lesson is saved. Practice earns a heart back (or wait), then *Continue lesson* picks up where you stopped.
- **Practice focus**: Practice and Speed use the notes you choose under "Practise › Choose": any single notes, or a preset (all, treble, bass, landmarks, ledger lines). Chosen notes you haven't met yet join once a lesson introduces them; if none are met yet, practice uses all notes.
- **Speed round**: 60 seconds, with a personal record. It counts for the streak from 10 right answers.
- **Daily reminder**: only on days you haven't practised. After 3 reminders in a row that you didn't react to (by opening the app), it stops, and the next time you open the app it asks whether to turn reminders back on. If Android's notification permission is refused, the reminder switches itself off.

The piano never scrolls: each clef gets one fixed window of 11–15 keys for the whole lesson (two fixed windows if its notes span more), and it only slides when the clef changes. A thin strip above it shows where that window sits on the full keyboard. Until you meet your first sharp or flat, a tap on a black key counts for the white key underneath. After that black keys always count, with a touch area wider than they look. The app is portrait-only.

## Where to change things

| What | File |
|---|---|
| Notes, landmarks, stages, hint wording | `core/src/main/kotlin/.../core/Curriculum.kt` |
| Pitches, clefs, staff positions, ledger lines | `core/.../core/Music.kt` |
| Spaced repetition, hearts, streak, levels, unlocking | `core/.../core/GameState.kt` |
| Building a lesson, adaptive pace, XP, scoring | `core/.../core/Lesson.kt` |
| Reminder rules | `core/.../core/Reminders.kt` |
| Look and colours | `app/.../ui/Theme.kt`, `Components.kt`, `Icons.kt` |
| Grand staff drawing | `app/.../ui/Staff.kt` (clef shapes in `Glyphs.kt`) |
| On-screen piano | `app/.../ui/Piano.kt` |
| Screens | `HomeScreen.kt`, `LessonScreen.kt`, `ResultScreen.kt`, `SettingsScreen.kt` |
| Key sound | `app/.../Sound.kt` |
| Reminder notification and timing | `app/.../ReminderWorker.kt` |

`core` is plain Kotlin with no Android code, so its tests run anywhere: `gradle :core:test`. The `app` module is only included when an Android SDK is present (Android Studio or GitHub).

Ready for later: `Pitch` has MIDI numbers, so a USB MIDI keyboard can be added as another way to answer.

## Building

**On GitHub, the easy way:** every push runs the tests, renders screenshots of every screen and builds a signed APK. On `main` every build becomes its own release `v0.1.<build number>`, and the screenshots are published as the `screenshots` pre-release. Other branches publish theirs as the `screenshots-dev` pre-release.

**In Android Studio:** open this folder and press Run. A debug build is signed with your own debug key, so it installs as a separate app and can't update the release build.

**Release signing (local):** create `keystore.properties` next to `settings.gradle.kts` (it is git-ignored):

```
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

On GitHub the same values come from the repository secrets `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`. Supernova has its own key (not Sanquin's); Amber keeps the backup. Keep the keystore. Updates must be signed with the same key or Android refuses to install them over the old version.

## Screenshots while developing

`./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'` renders every screen (home, lesson states, ledger-line extremes, results, settings, the reminder dialog) to `app/build/outputs/roborazzi/`. Add a test to `ScreenshotTest.kt` for any new screen.

## Credits

Clef and brace shapes come from the Noto Music font (SIL Open Font License, see `LICENSE-NotoMusic-OFL.txt`).
