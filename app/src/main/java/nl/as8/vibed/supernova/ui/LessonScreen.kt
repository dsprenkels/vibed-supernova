package nl.as8.vibed.supernova.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.as8.vibed.supernova.core.Answer
import nl.as8.vibed.supernova.core.ChordAsk
import nl.as8.vibed.supernova.core.ChordHelp
import nl.as8.vibed.supernova.core.Degree
import nl.as8.vibed.supernova.core.KeyboardWindows
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.Landmarks
import nl.as8.vibed.supernova.core.LessonKind
import nl.as8.vibed.supernova.core.LessonPlan
import nl.as8.vibed.supernova.core.LessonSession
import nl.as8.vibed.supernova.core.NoteCard
import nl.as8.vibed.supernova.core.Pitch
import nl.as8.vibed.supernova.core.landmarkHint
import nl.as8.vibed.supernova.core.mistakeHint
import nl.as8.vibed.supernova.core.keyIntro
import nl.as8.vibed.supernova.core.spoken

const val SPEED_SECONDS = 60

/** All the notes of [cards] on one keyboard (used for previews). The lesson itself uses [KeyboardWindows]. */
fun keyboardRange(cards: List<NoteCard>): Pair<Pitch, Pitch> {
    // Whole octaves, C to C, so the ends of the keyboard don't give the lowest or highest
    // answer away, and the keys sit where they always do.
    val lo = Math.floorDiv(cards.minOf { it.pitch.diatonic } - 1, 7) * 7
    var hi = (Math.floorDiv(cards.maxOf { it.pitch.diatonic } + 1, 7) + 1) * 7
    if (hi - lo < 14) hi = lo + 14
    return Pitch(lo) to Pitch(hi)
}

/** Where a pressed key would be written in the same clef, to show next to the note after a mistake. */
fun ghostFor(card: NoteCard, midi: Int): NoteCard? {
    if (card.askKey) return null
    // A black key is spelled the way the question is: as a flat after a flat, else as a sharp.
    val black = if (card.sounding.accidental < 0) Pitch.whiteKeyForMidi(midi + 1)?.let { Pitch(it.diatonic, -1) }
        else Pitch.whiteKeyForMidi(midi - 1)?.let { Pitch(it.diatonic, 1) }
    val p = Pitch.whiteKeyForMidi(midi) ?: black ?: return null
    return NoteCard(card.clef, p)
}

/** The name to write on the black key of [card], if it is a sharp or flat. */
fun blackName(card: NoteCard): Map<Int, String> =
    if (card.sounding.accidental != 0) mapOf(card.sounding.midi to card.sounding.letterLabel) else emptyMap()

/** Black keys can be tapped once sharps and flats are part of the lesson. */
fun needsBlackKeys(cards: List<NoteCard>) = cards.any { c -> c.playMidis.any { Pitch.whiteKeyForMidi(it) == null } }

/** Key colours after an answer: what you pressed, and where the right keys were. */
fun answerMarks(a: Answer?, range: Pair<Pitch, Pitch>): Map<Int, Color> {
    if (a == null) return emptyMap()
    val card = a.card
    val chord = card.chord
    return when {
        chord != null && card.ask == ChordAsk.NUMERAL -> emptyMap()
        // Keys you got right stay solid; the ones you didn't reach show lighter.
        chord != null && card.ask == ChordAsk.PLAY ->
            a.given.filter { it !in card.playMidis }.associateWith { KeyMark.wrong } +
                card.playMidis.associateWith { if (it in a.given) KeyMark.right else KeyMark.missed }
        a.correct -> mapOf(a.givenMidi to KeyMark.right)
        // "Any octave" answers: show every right key.
        card.askKey || card.ask == ChordAsk.NAME && chord != null ->
            mapOf(a.givenMidi to KeyMark.wrong) + (range.first.midi..range.second.midi).filter { card.accepts(it) }.associateWith { KeyMark.right }
        else -> mapOf(a.givenMidi to KeyMark.wrong, card.sounding.midi to KeyMark.right)
    }
}

/** The line above the staff: what to do with this card. */
fun promptFor(card: NoteCard, kind: LessonKind, tapped: Int = 0): String {
    val c = card.chord
    return when {
        c != null && card.ask == ChordAsk.PLAY ->
            "Play all ${card.playMidis.size} keys" + if (tapped > 0) " · $tapped/${card.playMidis.size}" else ""
        c != null && card.ask == ChordAsk.NAME -> "Which chord? Tap its root"
        c != null -> "Which chord in ${c.key.label}?"
        card.askKey -> "Which ${card.key!!.mode} key?"
        kind == LessonKind.SPEED -> "Speed round"
        kind == LessonKind.REVIEW -> "Practice"
        kind == LessonKind.TEST_OUT -> "Skip-ahead test"
        else -> "Play this note"
    }
}

private val PRAISE = listOf("Nice!", "Great!", "Yes!", "Spot on!", "Stellar!", "Nailed it!")

/** Runs a lesson: intro cards for new notes, then the questions. */
@Composable
fun LessonScreen(
    plan: LessonPlan,
    game: GameState,
    startHearts: Int,
    clock: () -> Long,
    onKeySound: (Int) -> Unit,
    onDone: (LessonSession) -> Unit,
) {
    val session = remember(plan) { LessonSession(plan, startHearts) }
    var introAt by remember(plan) { mutableIntStateOf(0) }
    var shownAt by remember(plan) { mutableLongStateOf(clock()) }
    var last by remember(plan) { mutableStateOf<Answer?>(null) }
    var tick by remember(plan) { mutableIntStateOf(0) } // forces recomposition after answers
    var speedEndsAt by remember(plan) { mutableLongStateOf(0L) }
    var nowMs by remember(plan) { mutableLongStateOf(clock()) }
    // Keys pressed so far for a chord: it is answered when all its keys are down, or on a wrong one.
    var taps by remember(plan) { mutableStateOf(listOf<Int>()) }
    // One intro per chord; naming and numbering get one the first time they come up.
    val intro = remember(plan) { ChordHelp.shownIntro(plan.intro, game.introducedCards) }
    val windows = remember(plan) { KeyboardWindows(plan.questions + plan.intro) }
    // Once you know sharps and flats, black keys always count, so a tap means what it says.
    val blackKeys = remember(plan) { needsBlackKeys(plan.questions + plan.intro + game.introducedCards) }
    fun rangeFor(c: NoteCard) = windows.forCard(c).let { Pitch(it.first) to Pitch(it.last) }
    val praise = remember(tick) { PRAISE.random() }

    BackHandler { onDone(session) }

    if (introAt < intro.size) {
        val card = intro[introAt]
        IntroView(card, introAt, intro.size, rangeFor(card), onKeySound, blackKeys) {
            introAt++
            shownAt = clock()
        }
        return
    }

    val isSpeed = plan.kind == LessonKind.SPEED
    if (isSpeed) {
        LaunchedEffect(plan) {
            speedEndsAt = clock() + SPEED_SECONDS * 1000L
            while (clock() < speedEndsAt) { delay(100); nowMs = clock() }
            onDone(session)
        }
    }

    fun next() {
        last = null
        taps = emptyList()
        shownAt = clock()
        if (session.finished) onDone(session)
    }

    // A right answer moves on by itself.
    val a = last
    if (a != null && (a.correct || isSpeed)) {
        LaunchedEffect(a) {
            delay(if (a.correct) 450 else 650)
            next()
        }
    }

    tick.let { } // read so answers recompose
    val card = a?.card ?: session.current ?: return
    val marks = if (a == null) taps.associateWith { KeyMark.right } else answerMarks(a, rangeFor(card))
    LessonView(
        kind = plan.kind,
        progress = if (isSpeed) 1f - ((speedEndsAt - nowMs).coerceAtLeast(0) / (SPEED_SECONDS * 1000f))
            else (plan.doneBefore + session.done).toFloat() / (plan.doneBefore + session.total),
        hearts = if (plan.kind == LessonKind.TEST_OUT) session.mistakesLeft else session.hearts,
        combo = session.combo,
        score = session.answers.count { it.correct },
        secondsLeft = if (isSpeed) ((speedEndsAt - nowMs).coerceAtLeast(0) / 1000).toInt() else 0,
        card = card,
        answer = a,
        praise = praise,
        // A test shows no landmark tags, and letters only if you chose "Always".
        scaffold = plan.kind != LessonKind.TEST_OUT && game.scaffoldFor(card),
        labels = if (plan.kind == LessonKind.TEST_OUT) game.letterLabels == nl.as8.vibed.supernova.core.LetterLabels.ON else game.scaffoldFor(card),
        range = rangeFor(card),
        marks = marks,
        tapped = taps.size,
        blackKeys = blackKeys,
        blackNames = if (a != null && !a.correct) blackName(a.card) else emptyMap(),
        onKey = { midi ->
            if (last == null && card.chord != null && card.ask == ChordAsk.PLAY) {
                if (midi in taps) {
                    taps = taps - midi // tap again to let go of a key
                } else {
                    if (midi >= 0) onKeySound(midi)
                    taps = taps + midi
                    if (midi !in card.playMidis || taps.toSet() == card.playMidis.toSet()) {
                        last = session.answerAll(taps, clock() - shownAt)
                        tick++
                    }
                }
            } else if (last == null) {
                if (midi >= 0) onKeySound(midi)
                last = session.answer(midi, clock() - shownAt)
                tick++
            }
        },
        onContinue = { next() },
        onClose = { onDone(session) },
    )
}

/** Everything on the lesson screen, without the logic, so it can be shown in screenshots. */
@Composable
fun LessonView(
    kind: LessonKind,
    progress: Float,
    hearts: Int,
    combo: Int,
    score: Int,
    secondsLeft: Int,
    card: NoteCard,
    answer: Answer?,
    praise: String,
    scaffold: Boolean,
    labels: Boolean,
    range: Pair<Pitch, Pitch>,
    marks: Map<Int, Color>,
    onKey: (Int) -> Unit,
    onContinue: () -> Unit,
    onClose: () -> Unit,
    blackKeys: Boolean = false,
    blackNames: Map<Int, String> = emptyMap(),
    tapped: Int = 0,
) {
    val isSpeed = kind == LessonKind.SPEED
    SpaceBackground(seed = 11) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Top bar: close, progress (or time), hearts (or score).
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    GameIcon(Icon.CLOSE, size = 22.dp)
                }
                Spacer(Modifier.width(6.dp))
                GameProgress(
                    if (isSpeed) 1f - progress else progress, Modifier.weight(1f), height = 18.dp,
                    brush = if (isSpeed) Brush.horizontalGradient(listOf(Nova.teal, Nova.sky)) else Brush.horizontalGradient(listOf(Nova.gold, Nova.orange)),
                )
                Spacer(Modifier.width(10.dp))
                when (kind) {
                    LessonKind.SPEED -> StatPill(Icon.CLOCK, "${secondsLeft}s", Nova.sky)
                    LessonKind.LESSON -> StatPill(Icon.HEART, "$hearts", Nova.red)
                    LessonKind.REVIEW -> StatPill(Icon.HEART, "+1", Nova.violet)
                    LessonKind.TEST_OUT -> StatPill(Icon.HEART, "$hearts", Nova.violet)
                }
            }
            // Prompt line, which turns into praise after a right answer.
            Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                val ok = answer?.correct == true
                Text(
                    when {
                        ok -> praise + (card.chord?.let { c ->
                            // Link the letter name and the number every time.
                            when (card.ask) {
                                ChordAsk.PLAY -> ""
                                ChordAsk.NAME -> if (c.degree.seventh) " ${c.name}, root ${c.root.letterLabel}" else " ${c.name} = ${c.degree.romanIn(c.key)}"
                                ChordAsk.NUMERAL -> " ${c.name} = ${c.degree.romanIn(c.key)}"
                            }
                        } ?: "")
                        answer != null && isSpeed -> "It was ${card.label}"
                        else -> promptFor(card, kind, tapped)
                    },
                    color = when { ok -> Nova.teal; answer != null && isSpeed -> Nova.red; else -> Nova.text },
                    fontWeight = FontWeight.Black, fontSize = 22.sp,
                )
                if (ok && answer.ms <= 2500 && !isSpeed) {
                    Spacer(Modifier.width(8.dp))
                    StatPill(Icon.BOLT, "fast", Nova.gold)
                }
                Grow()
                if (isSpeed) {
                    StatPill(Icon.STAR, "$score", Nova.gold)
                } else if (combo >= 3) {
                    StatPill(Icon.FLAME, "$combo", Nova.orange)
                }
            }
            if (card.askKey) {
                Text(
                    card.key!!.let { k -> if (k.minor) "Same signature as ${k.relativeMajor.label}: tap the minor key's home note" else "Tap its home note (tonic), in any octave" },
                    Modifier.padding(start = 20.dp, bottom = 2.dp),
                    color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            val look = when { answer == null -> NoteLook.PLAIN; answer.correct -> NoteLook.RIGHT; else -> NoteLook.WRONG }
            GrandStaff(
                card,
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp),
                look = look,
                ghost = if (answer != null && !answer.correct && card.chord == null) ghostFor(card, answer.givenMidi) else null,
                scaffold = scaffold,
                noteLabel = if (answer != null && !isSpeed) when {
                    card.chord != null -> card.chord!!.name
                    card.askKey -> card.key!!.label
                    else -> card.sounding.label
                } else null,
            )
            // After a mistake the explanation slides in between the staff and the keys,
            // so both stay visible.
            AnimatedVisibility(
                visible = answer != null && !answer.correct && !isSpeed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                if (answer != null) FeedbackPanel(answer, onContinue)
            }
            Spacer(Modifier.height(8.dp))
            if (card.chord != null && card.ask == ChordAsk.NUMERAL) {
                NumeralChoices(card, answer, scaffold, Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 14.dp), onKey)
            } else {
            // One fixed window per clef: no scrolling, it only slides when the clef changes.
                LessonKeyboard(
                    range.first, range.second,
                    Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 4.dp),
                    labels = labels, marks = marks, enabled = answer == null, blackKeys = blackKeys, blackNames = blackNames, onKey = onKey,
                )
            }
        }
    }
}

/** I, IV and V7 as three big buttons, for "which chord in this key?". */
@Composable
private fun NumeralChoices(card: NoteCard, answer: Answer?, scaffold: Boolean, modifier: Modifier, onPick: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (d in listOf(Degree.I, Degree.IV, Degree.V7)) {
                val right = card.chord!!.degree == d
                val (face, lip) = when {
                    answer == null -> Nova.violet to Nova.violetDark
                    right -> Nova.teal to Nova.tealDark
                    answer.givenMidi == d.answerCode -> Nova.red to Nova.redDark
                    else -> Nova.panelHi to Nova.panelLo
                }
                ChunkyButton(d.romanIn(card.chord!!.key), { if (answer == null) onPick(d.answerCode) }, Modifier.weight(1f), color = face, lip = lip, height = 72.dp, caps = false)
            }
        }
        if (scaffold) {
            Spacer(Modifier.height(12.dp))
            Text(
                card.chord!!.key.let { k -> "Count up the ${k.label} scale: ${Degree.I.romanIn(k)} is the home note, ${Degree.IV.romanIn(k)} is built on the 4th, V7 on the 5th." },
                Modifier.fillMaxWidth(), color = Nova.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FeedbackPanel(answer: Answer, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF45172A))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                GameIcon(Icon.CLOSE, size = 18.dp, tint = Nova.redDark)
            }
            Spacer(Modifier.width(10.dp))
            Text("It was ${answer.card.label}", color = Nova.red, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(mistakeHint(answer.card, answer.givenMidi), color = Nova.text, fontSize = 15.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(10.dp))
        ChunkyButton("Continue", onContinue, Modifier.fillMaxWidth(), color = Nova.red, lip = Nova.redDark, height = 46.dp)
    }
}

/** Shown once for every new note: what it looks like, where it is, and how to find it from a landmark. */
@Composable
fun IntroView(card: NoteCard, index: Int, count: Int, range: Pair<Pitch, Pitch>, onKeySound: (Int) -> Unit, blackKeys: Boolean = false, onNext: () -> Unit) {
    val landmark = Landmarks.of(card)
    SpaceBackground(seed = 5) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Nova.novaBrush).padding(horizontal = 10.dp, vertical = 4.dp),
                ) { Text(when { card.chord != null && card.ask != ChordAsk.PLAY -> "NEW QUESTION"; card.chord != null -> "NEW CHORD"; card.askKey -> "NEW KEY"; else -> "NEW NOTE" }, color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.5.sp) }
                Grow()
                Text("${index + 1} of $count", color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Text(
                when {
                    card.chord != null -> when (card.ask) {
                        ChordAsk.PLAY -> card.chord!!.let { c -> "${c.name} · ${c.degree.romanIn(c.key)}" + if (c.key.minor) " in ${c.key.short}m" else "" }
                        ChordAsk.NAME -> "Name the chord"
                        ChordAsk.NUMERAL -> "Number the chord"
                    }
                    card.askKey -> card.key!!.label
                    card.key != null -> card.sounding.label
                    else -> landmark?.title ?: card.pitch.label
                },
                Modifier.padding(horizontal = 20.dp), color = Nova.text, fontWeight = FontWeight.Black, fontSize = 32.sp,
            )
            Text(
                when {
                    card.chord != null -> when (card.ask) {
                        ChordAsk.PLAY -> "Play all its keys: ${card.chord!!.played} (${card.chord!!.inversionName})"
                        ChordAsk.NAME -> "Tap its root, in any octave: ${card.chord!!.root.letterLabel} for ${card.chord!!.name}"
                        ChordAsk.NUMERAL -> card.chord!!.let { c -> "${Degree.I.romanIn(c.key)}, ${Degree.IV.romanIn(c.key)} or V7 in ${c.key.label}? This one is ${c.degree.romanIn(c.key)}" }
                    }
                    card.askKey -> "${card.key!!.signatureWords.replaceFirstChar { it.uppercase() }} · tap ${card.key!!.short}, the home note (tonic), in any octave"
                    card.key != null -> "Written ${card.pitch.label}, in ${card.key!!.label} (${card.clef.label} clef)"
                    card.pitch.accidental != 0 -> "Say \"${spoken(card.pitch)}\" · ${card.clef.label} clef"
                    else -> "${card.pitch.label} in the ${card.clef.label} clef"
                },
                Modifier.padding(horizontal = 20.dp), color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            )
            Spacer(Modifier.height(10.dp))
            GrandStaff(card, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp), look = NoteLook.RIGHT, scaffold = true, noteLabel = when { card.chord != null -> card.chord!!.name; card.askKey -> null; else -> card.sounding.label })
            Spacer(Modifier.height(10.dp))
            Text(
                if (card.askKey) keyIntro(card.key!!) else landmarkHint(card), Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = Nova.text, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Start,
            )
            Spacer(Modifier.height(10.dp))
            LessonKeyboard(
                range.first, range.second,
                Modifier.fillMaxWidth().height(172.dp).padding(horizontal = 6.dp),
                labels = true, marks = (if (card.chord != null) card.playMidis else (range.first.midi..range.second.midi).filter { card.accepts(it) }).associateWith { KeyMark.right }, blackKeys = blackKeys, blackNames = blackName(card), onKey = onKeySound,
            )
            Spacer(Modifier.height(12.dp))
            ChunkyButton("Got it", onNext, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Nova.teal, lip = Nova.tealDark, textColor = Nova.spaceDeep)
            Spacer(Modifier.height(14.dp))
        }
    }
}

