package de.joeld.partyspiele

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight

private val specials = listOf(WolfRole.SEER, WolfRole.WITCH, WolfRole.HUNTER, WolfRole.CUPID)

@Composable
private fun roleName(role: WolfRole) = tr(when (role) {
    WolfRole.VILLAGER -> R.string.wolf_role_villager
    WolfRole.WOLF -> R.string.wolf_role_wolf
    WolfRole.SEER -> R.string.wolf_role_seer
    WolfRole.WITCH -> R.string.wolf_role_witch
    WolfRole.CUPID -> R.string.wolf_role_cupid
    WolfRole.HUNTER -> R.string.wolf_role_hunter
})

@Composable
private fun roleDescription(role: WolfRole) = tr(when (role) {
    WolfRole.VILLAGER -> R.string.wolf_desc_villager
    WolfRole.WOLF -> R.string.wolf_desc_wolf
    WolfRole.SEER -> R.string.wolf_desc_seer
    WolfRole.WITCH -> R.string.wolf_desc_witch
    WolfRole.CUPID -> R.string.wolf_desc_cupid
    WolfRole.HUNTER -> R.string.wolf_desc_hunter
})

@Composable
fun WerwolfGame(onExit: () -> Unit) {
    val acc = Accents.wolf
    var players by rememberSaveable { mutableIntStateOf(8) }
    var wolves by rememberSaveable { mutableIntStateOf(2) }
    var enabled by rememberSaveable { mutableIntStateOf(7) }
    var runoff by rememberSaveable { mutableStateOf(false) }
    var parity by rememberSaveable { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("wolf", 0)
    var spoken by rememberSaveable { mutableStateOf(prefs.getBoolean("spoken", true)) }
    var started by remember { mutableStateOf(false) }
    var previous by remember { mutableStateOf<WolfPhase?>(null) }
    var complete by remember { mutableIntStateOf(-1) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lines = remember { ctx.resources.getStringArray(R.array.wolf_lines) }
    val voice = remember { WolfVoice(ctx.applicationContext) }
    DisposableEffect(voice) { onDispose { voice.close() } }
    var muted by remember { mutableStateOf(false) }
    var exit by remember { mutableStateOf(false) }
    var round by remember { mutableStateOf<WolfRound?>(null) }
    var dealt by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var inspected by remember { mutableStateOf<Pair<Int, WolfRole>?>(null) }
    var deaths by remember { mutableStateOf(emptyList<Int>()) }
    val r = round
    val title = tr(R.string.wolf_title)
    val back = { if (r == null) onExit() else exit = true }
    fun start() {
        val selected = specials.filterIndexed { i, _ -> enabled and (1 shl i) != 0 }
        val deck = List(wolves) { WolfRole.WOLF } + selected +
            List(players - wolves - selected.size) { WolfRole.VILLAGER }
        round = WolfRound(deck.shuffled(), runoff, parity)
        dealt = 0
        started = false
        previous = null
        complete = -1
        muted = false
        revision = 0
        inspected = null
        deaths = emptyList()
    }
    fun changed() {
        if (r != null && r.phase in setOf(WolfPhase.HUNTER, WolfPhase.DAWN, WolfPhase.NIGHT_READY, WolfPhase.OVER)) {
            deaths = (deaths + r.eliminated).distinct()
        }
        revision++
    }
    BackHandler { if (settings) settings = false else back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(title, back, if (r == null) ({ settings = true }) else null)
        if (r == null) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StepperRow(tr(R.string.wolf_players), players, 5, 20) {
                    players = it
                    wolves = wolves.coerceAtMost((players - 1) / 2)
                    while (players < wolves + Integer.bitCount(enabled)) enabled = enabled and (enabled - 1)
                }
                StepperRow(tr(R.string.wolf_wolves), wolves, 1, minOf((players - 1) / 2, players - Integer.bitCount(enabled))) { wolves = it }
                Text(tr(R.string.wolf_special_roles), style = MaterialTheme.typography.bodyLarge)
                CardGrid(specials.indices.toList(), 2) { i, m ->
                    val bit = 1 shl i
                    val on = enabled and bit != 0
                    PickCard(on, roleName(specials[i]), m.height(64.dp), tilt = 0f, onClick = {
                        if (on) enabled = enabled and bit.inv()
                        else if (players > wolves + Integer.bitCount(enabled)) enabled = enabled or bit
                    }) { color ->
                        Text(roleName(specials[i]), color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                SwitchRow(tr(R.string.wolf_runoff), runoff) { runoff = it }
                SwitchRow(tr(R.string.wolf_parity), parity) { parity = it }
                val villagers = players - wolves - Integer.bitCount(enabled)
                Text(tr(R.string.wolf_villagers_remaining, villagers), style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.padding(20.dp)) { BigButton(tr(R.string.start), acc, enabled = players >= wolves + Integer.bitCount(enabled)) { start() } }
        } else if (dealt < r.roles.size) {
            SecretReveal(r.roles.size, dealt, acc, { if (dealt == it) dealt++ }) { i ->
                FitText(roleName(r.roles[i]), Modifier.fillMaxWidth(), maxSize = 54.sp, color = acc.text)
                Spacer(Modifier.height(16.dp))
                Text(roleDescription(r.roles[i]), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
        } else if (!started) {
            WolfPage({ BigButton(lines[16], acc) { started = true } }) {
                WolfCard(tr(R.string.wolf_night, 1), if (spoken) lines[15] else lines[14])
            }
        } else if (inspected != null) {
            val (i, role) = inspected!!
            WolfPage({ BigButton(tr(R.string.wolf_role_seen), acc) { inspected = null } }) {
                WolfCard(roleName(role), tr(R.string.player_n, i + 1))
            }
        } else key(revision) {
            val phase = remember { r.phase }
            val prompts = remember { cues(previous, phase).map { if (it == 12 && r.winner == WolfWinner.LOVERS) 23 else it } }
            var step by remember { mutableIntStateOf(0) }
            val manual = !spoken || muted
            fun advance() {
                step++
                if (step >= prompts.size) { complete = revision; previous = phase }
            }
            LaunchedEffect(step, exit, manual) {
                if (prompts.isEmpty()) { previous = phase; complete = revision }
                else if (exit) voice.close()
                else if (!manual && step < prompts.size) {
                    val cue = prompts[step]
                    if (voice.say(cue)) {
                        kotlinx.coroutines.delay(if (cue == 0) 3000L else if (cue in listOf(2,4,6)) 1900L else 300L)
                        advance()
                    } else muted = true
                }
            }
            var selected by remember { mutableStateOf<Int?>(null) }
            if (complete != revision && step < prompts.size) {
                WolfPage({ if (manual) BigButton(lines[18], acc, sound = false) { advance() } }) {
                    WolfCard(if (prompts[step] <= 6 || prompts[step] in 20..22) tr(R.string.wolf_night, r.night) else title, lines[prompts[step]])
                    if (muted) Text(lines[17])
                }
            } else if (phase == WolfPhase.PAIR) {
                var index by remember { mutableIntStateOf(0) }
                SecretReveal(r.roles.size, index, acc, { i ->
                    if (i == index) {
                        if (i == r.roles.lastIndex) { r.next(); changed() } else index++
                    }
                }) { i ->
                    val partner = r.partner(i)
                    FitText(if (partner == null) lines[27] else lines[26], Modifier.fillMaxWidth(), maxSize = 34.sp)
                    if (partner != null) FitText(tr(R.string.player_n, partner + 1), Modifier.fillMaxWidth(), maxSize = 44.sp, color = acc.text)
                }
            } else when (phase) {
                WolfPhase.PAIR -> Unit
                WolfPhase.MATCH -> {
                    var pair by remember { mutableStateOf(emptySet<Int>()) }
                    WolfPage({ BigButton(lines[28], acc, enabled = pair.size == 2) { r.link(pair.first(), pair.last()); changed() } }) {
                        Prompt(lines[20])
                        PlayerPicker(r.alive.sorted(), pair) { i ->
                            pair = if (i in pair) pair - i else if (pair.size < 2) pair + i else setOf(pair.last(), i)
                        }
                    }
                }
                WolfPhase.SEER, WolfPhase.WOLVES, WolfPhase.POISON, WolfPhase.HUNTER -> WolfPage({
                    BigButton(tr(R.string.wolf_confirm_target), acc, enabled = selected != null) {
                        selected?.let { i ->
                            when (phase) {
                                WolfPhase.SEER -> inspected = i to r.inspect(i)
                                WolfPhase.WOLVES -> r.attack(i)
                                WolfPhase.POISON -> r.poison(i)
                                WolfPhase.HUNTER -> r.shoot(i)
                                else -> Unit
                            }
                            changed()
                        }
                    }
                    if (phase == WolfPhase.POISON) SoftButton(tr(R.string.wolf_skip)) { r.poison(null); changed() }
                }) {
                    if (phase == WolfPhase.HUNTER) Deaths(r, deaths, R.string.wolf_no_death)
                    Prompt(tr(when (phase) {
                        WolfPhase.SEER -> R.string.wolf_choose_seer
                        WolfPhase.WOLVES -> R.string.wolf_choose_wolves
                        WolfPhase.POISON -> R.string.wolf_poison
                        else -> R.string.wolf_choose_hunter
                    }))
                    PlayerPicker(r.targets, setOfNotNull(selected)) { selected = if (selected == it) null else it }
                }
                WolfPhase.HEAL -> WolfPage({
                    BigButton(tr(R.string.wolf_save), acc) { r.heal(true); changed() }
                    SoftButton(tr(R.string.wolf_skip)) { r.heal(false); changed() }
                }) { WolfCard(roleName(WolfRole.WITCH), tr(R.string.wolf_heal, (r.victim ?: 0) + 1)) }
                WolfPhase.DAWN -> WolfPage({ BigButton(tr(R.string.wolf_to_discuss), acc) { r.next(); deaths = emptyList(); changed() } }) {
                    WolfCard(tr(R.string.wolf_day, r.night), tr(R.string.wolf_dawn))
                    Deaths(r, deaths, R.string.wolf_no_death)
                }
                WolfPhase.DISCUSS -> WolfPage({ BigButton(tr(R.string.wolf_to_vote), acc) { r.next(); changed() } }) {
                    WolfCard(tr(R.string.wolf_discuss), tr(R.string.wolf_discuss_hint))
                }
                WolfPhase.VOTE -> {
                    val tally = remember { mutableStateMapOf<Int, Int>() }
                    val remaining = r.alive.size - tally.values.sum()
                    WolfPage({ BigButton(tr(R.string.wolf_confirm_vote), acc, enabled = remaining == 0) { r.vote(tally.toMap()); changed() } }) {
                        Prompt(tr(if (r.targets.size < r.alive.size) R.string.wolf_runoff_title else R.string.wolf_votes))
                        Text(tr(R.string.wolf_vote_hint), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        r.targets.forEach { i ->
                            val votes = tally[i] ?: 0
                            StepperRow(tr(R.string.player_n, i + 1), votes, 0, votes + remaining) { tally[i] = it }
                        }
                    }
                }
                WolfPhase.NIGHT_READY -> WolfPage({ BigButton(tr(R.string.wolf_next_night), acc) { deaths = emptyList(); r.next(); changed() } }) {
                    WolfCard(tr(R.string.wolf_day, r.night), "")
                    Deaths(r, deaths, R.string.wolf_nobody_out)
                }
                WolfPhase.OVER -> WolfPage({ BigButton(tr(R.string.to_setup), acc) { round = null } }) {
                    WolfCard(if (r.winner == WolfWinner.LOVERS) lines[23] else tr(when (r.winner) {
                        WolfWinner.VILLAGE -> R.string.wolf_village_wins
                        WolfWinner.WOLVES -> R.string.wolf_wolves_win
                        else -> R.string.wolf_draw
                    }), "")
                    Deaths(r, deaths, R.string.wolf_nobody_out)
                }
            }
        }
    }
    if (settings) SettingsSheet(title, { settings = false }) {
        Row(Modifier.fillMaxWidth().toggleable(value = !spoken, role = androidx.compose.ui.semantics.Role.Switch) { manual ->
            spoken = !manual
            prefs.edit().putBoolean("spoken", !manual).apply()
        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(lines[29], Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            androidx.compose.material3.Switch(checked = !spoken, onCheckedChange = null)
        }
        if (!spoken) Text(lines[14], style = MaterialTheme.typography.bodyMedium)
    }
    if (exit) AlertDialog(onDismissRequest = { exit = false }, title = { Text(tr(R.string.wolf_exit_title)) },
        confirmButton = { TextButton(onClick = onExit) { Text(tr(R.string.wolf_exit)) } },
        dismissButton = { TextButton(onClick = { exit = false }) { Text(tr(R.string.wolf_back_game)) } })
}

/** Scrolling content with the actions fixed at the bottom, like in the other games. */
@Composable
private fun WolfPage(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        Column(Modifier.padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

@Composable
private fun Prompt(text: String) =
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

@Composable
private fun CardGrid(items: List<Int>, columns: Int, card: @Composable (Int, Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { card(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PlayerPicker(players: List<Int>, picked: Set<Int>, onPick: (Int) -> Unit) {
    val columns = if (players.size > 12) 4 else 3
    CardGrid(players, columns) { i, m ->
        PickCard(i in picked, tr(R.string.player_n, i + 1), m.aspectRatio(0.86f), onClick = { onPick(i) }) { color ->
            Text("${i + 1}", color = color, fontSize = 44.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** Playing card that lifts and fills when picked. */
@Composable
private fun PickCard(picked: Boolean, label: String, modifier: Modifier, tilt: Float = 1f, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val acc = Accents.wolf
    val cs = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (picked) acc.text else cs.surfaceContainerHigh, tween(130), label = "fill")
    val ink by animateColorAsState(if (!picked) cs.onSurface else if (isDark()) Ink else Paper, tween(130), label = "ink")
    val lift by animateFloatAsState(if (picked) 1f else 0f, spring(0.5f, 600f), label = "lift")
    Box(
        modifier
            .graphicsLayer { translationY = -5.dp.toPx() * lift * tilt; rotationZ = -2f * lift * tilt }
            .bouncy(onClick = onClick)
            .semantics { contentDescription = label; selected = picked }
            .playCard(fill, ink.copy(alpha = if (picked) 1f else 0.5f)),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.clearAndSetSemantics { }) { content(ink) } }
}

@Composable
private fun WolfCard(title: String, subtitle: String) {
    val acc = Accents.wolf
    Column(Modifier.fillMaxWidth().playCard(acc.fill, Ink).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArtImage(Art.Wolf, Ink, acc.fill, 76.dp)
        FitText(title, Modifier.fillMaxWidth(), maxSize = 39.sp, color = Ink)
        if (subtitle.isNotBlank()) Text(subtitle, color = Ink, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Deaths(r: WolfRound, deaths: List<Int>, none: Int) {
    if (deaths.isEmpty()) Prompt(tr(none))
    for (i in deaths) Prompt(tr(R.string.player_n, i + 1) + " · " + roleName(r.roles[i]))
}
