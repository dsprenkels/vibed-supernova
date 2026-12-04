package nl.as8.vibed.supernova.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.LetterLabels

@Composable
fun SettingsScreen(
    s: GameState,
    onBack: () -> Unit,
    onLabels: (LetterLabels) -> Unit,
    onSound: (Boolean) -> Unit,
    onGoal: (Int) -> Unit,
    onReminder: (Boolean) -> Unit,
    onReminderTime: () -> Unit,
) {
    SpaceBackground(seed = 9) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    GameIcon(Icon.CLOSE, size = 22.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text("Settings", color = Nova.text, fontWeight = FontWeight.Black, fontSize = 24.sp)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SectionTitle("Letters on the keys", Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
                Panel(Modifier.fillMaxWidth()) {
                    Segmented(
                        listOf(LetterLabels.AUTO to "Fade out", LetterLabels.ON to "Always", LetterLabels.OFF to "Never"),
                        s.letterLabels, onLabels,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        when (s.letterLabels) {
                            LetterLabels.AUTO -> "Letters (and landmark tags on the staff) show while a note is new, and disappear once you know it."
                            LetterLabels.ON -> "Letters always show on the keys."
                            LetterLabels.OFF -> "No letters: read straight from the staff to the key."
                        },
                        color = Nova.textDim, fontSize = 14.sp, lineHeight = 19.sp,
                    )
                }
                SectionTitle("Sound", Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                Panel(Modifier.fillMaxWidth()) {
                    ToggleRow("Play the key you press", "The note itself is never played: you read it.", s.keySound, onSound)
                }
                SectionTitle("Daily goal", Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                Panel(Modifier.fillMaxWidth()) {
                    Segmented(listOf(10 to "Easy 10", 30 to "Steady 30", 50 to "Keen 50"), s.dailyGoal, onGoal)
                    Spacer(Modifier.height(10.dp))
                    Text("XP per day. One lesson is about 2–3 minutes and 40–55 XP.", color = Nova.textDim, fontSize = 14.sp)
                }
                SectionTitle("Reminder", Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                Panel(Modifier.fillMaxWidth()) {
                    ToggleRow("Daily reminder", "Only on days you haven't practised. Stops by itself after 3 ignored reminders.", s.reminder.enabled, onReminder)
                    if (s.reminder.enabled) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Nova.panelLo).clickable(onClick = onReminderTime).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GameIcon(Icon.BELL, size = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Time", color = Nova.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Grow()
                            Text("%02d:%02d".format(s.reminder.hour, s.reminder.minute), color = Nova.gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                    }
                }
                SectionTitle("Your stats", Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                Panel(Modifier.fillMaxWidth()) {
                    StatLine("Notes learned", "${s.memory.values.count { it.learned }} / ${nl.as8.vibed.supernova.core.Curriculum.allNotes.size}")
                    StatLine("Lessons", "${s.lessonsDone}")
                    StatLine("Best streak", "${s.bestStreak} days")
                    StatLine("Speed round record", "${s.speedBest}")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = Nova.textDim, fontSize = 15.sp)
        Grow()
        Text(value, color = Nova.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
private fun ToggleRow(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Nova.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(text, color = Nova.textDim, fontSize = 13.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            on, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Nova.teal, checkedThumbColor = Color.White, uncheckedTrackColor = Nova.panelLo, uncheckedBorderColor = Nova.outline, uncheckedThumbColor = Nova.textDim),
        )
    }
}

@Composable
private fun <T> Segmented(options: List<Pair<T, String>>, value: T, onPick: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Nova.panelLo).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((v, label) in options) {
            val on = v == value
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (on) Nova.orange else Color.Transparent)
                    .clickable { onPick(v) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Color.White else Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Asked when the app paused reminders because three in a row were ignored. */
@Composable
fun ReEnableReminderDialog(onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        containerColor = Nova.panel,
        icon = { GameIcon(Icon.BELL, size = 40.dp) },
        title = { Text("Turn reminders back on?", color = Nova.text, fontWeight = FontWeight.Black, textAlign = TextAlign.Center) },
        text = {
            Text(
                "The last three daily reminders went unanswered, so Supernova stopped sending them. Want them back?",
                color = Nova.textDim, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        },
        confirmButton = { TextButton(onClick = onYes) { Text("YES, REMIND ME", color = Nova.orange, fontWeight = FontWeight.Black) } },
        dismissButton = { TextButton(onClick = onNo) { Text("NO THANKS", color = Nova.textDim, fontWeight = FontWeight.Bold) } },
    )
}
