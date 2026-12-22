package de.joeld.partyspiele

import androidx.activity.compose.BackHandler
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

private val specials = listOf(WolfRole.SEER, WolfRole.WITCH, WolfRole.HUNTER)

@Composable
private fun roleName(role: WolfRole) = tr(when (role) {
    WolfRole.VILLAGER -> R.string.wolf_role_villager
    WolfRole.WOLF -> R.string.wolf_role_wolf
    WolfRole.SEER -> R.string.wolf_role_seer
    WolfRole.WITCH -> R.string.wolf_role_witch
    WolfRole.HUNTER -> R.string.wolf_role_hunter
})

@Composable
private fun roleDescription(role: WolfRole) = tr(when (role) {
    WolfRole.VILLAGER -> R.string.wolf_desc_villager
    WolfRole.WOLF -> R.string.wolf_desc_wolf
    WolfRole.SEER -> R.string.wolf_desc_seer
    WolfRole.WITCH -> R.string.wolf_desc_witch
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
    var spoken by rememberSaveable { mutableStateOf(true) }
    var started by remember { mutableStateOf(false) }
    var previous by remember { mutableStateOf<WolfPhase?>(null) }
    var complete by remember { mutableIntStateOf(-1) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lang = Lang.res ?: ctx.resources
    val lines = lang.getStringArray(R.array.wolf_lines)
    val voice = remember(lang) { WolfVoice(ctx.applicationContext, lang.configuration.locales[0]) }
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
    BackHandler { back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(title, back)
        if (r == null) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchRow(lines[13], spoken) { spoken = it }
                if (!spoken) Text(lines[14], style = MaterialTheme.typography.bodyMedium)
                StepperRow(tr(R.string.wolf_players), players, 5, 20) {
                    players = it
                    wolves = wolves.coerceAtMost((players - 1) / 2)
                    while (players <= wolves + Integer.bitCount(enabled)) enabled = enabled and (enabled - 1)
                }
                StepperRow(tr(R.string.wolf_wolves), wolves, 1, minOf((players - 1) / 2, players - Integer.bitCount(enabled) - 1)) { wolves = it }
                specials.forEachIndexed { i, role ->
                    val bit = 1 shl i
                    SwitchRow(roleName(role), enabled and bit != 0) { on ->
                        if (!on || players > wolves + Integer.bitCount(enabled) + 1) enabled = if (on) enabled or bit else enabled and bit.inv()
                    }
                }
                SwitchRow(tr(R.string.wolf_runoff), runoff) { runoff = it }
                SwitchRow(tr(R.string.wolf_parity), parity) { parity = it }
                val villagers = players - wolves - Integer.bitCount(enabled)
                Text(tr(R.string.wolf_villagers_remaining, villagers), style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.padding(20.dp)) { BigButton(tr(R.string.start), acc, enabled = players > wolves + Integer.bitCount(enabled)) { start() } }
        } else if (dealt < r.roles.size) {
            SecretReveal(r.roles.size, dealt, acc, { if (dealt == it) dealt++ }) { i ->
                FitText(roleName(r.roles[i]), Modifier.fillMaxWidth(), maxSize = 54.sp, color = acc.text)
                Spacer(Modifier.height(16.dp))
                Text(roleDescription(r.roles[i]), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
        } else if (!started) {
            WolfPage {
                WolfCard(tr(R.string.wolf_night, 1), if (spoken) lines[15] else lines[14])
                BigButton(lines[16], acc) { started = true }
            }
        } else if (inspected != null) {
            val (i, role) = inspected!!
            WolfPage {
                WolfCard(roleName(role), tr(R.string.player_n, i + 1))
                BigButton(tr(R.string.wolf_role_seen), acc) { inspected = null }
            }
        } else key(revision) {
            val phase = remember { r.phase }
            val prompts = remember { cues(previous, phase) }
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
                    if (voice.say(lines[cue])) {
                        kotlinx.coroutines.delay(if (cue == 0) 3000L else if (cue in listOf(2,4,6)) 1900L else 300L)
                        advance()
                    } else muted = true
                }
            }
            var selected by remember { mutableStateOf<Int?>(null) }
            if (complete != revision && step < prompts.size) {
                WolfPage {
                    WolfCard(if (prompts[step] <= 6) tr(R.string.wolf_night, r.night) else title, lines[prompts[step]])
                    if (muted) Text(lines[17])
                    if (manual) BigButton(lines[18], acc, sound = false) { advance() }
                    else TextButton(onClick = { voice.close(); muted = true }) { Text(lines[19]) }
                }
            } else WolfPage {
                when (phase) {
                    WolfPhase.SEER, WolfPhase.WOLVES, WolfPhase.POISON, WolfPhase.HUNTER -> {
                        if (phase == WolfPhase.HUNTER) Deaths(r, deaths)
                        val prompt = when (phase) {
                            WolfPhase.SEER -> R.string.wolf_choose_seer
                            WolfPhase.WOLVES -> R.string.wolf_choose_wolves
                            WolfPhase.POISON -> R.string.wolf_poison
                            else -> R.string.wolf_choose_hunter
                        }
                        Text(tr(prompt), style = MaterialTheme.typography.headlineSmall)
                        r.targets.forEach { i ->
                            BigButton((if (selected == i) "✓  " else "") + tr(R.string.player_n, i + 1), acc) { selected = i }
                        }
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
                        if (phase == WolfPhase.POISON) TextButton(onClick = { r.poison(null); changed() }) { Text(tr(R.string.wolf_skip)) }
                    }
                    WolfPhase.HEAL -> {
                        WolfCard(roleName(WolfRole.WITCH), tr(R.string.wolf_heal, (r.victim ?: 0) + 1))
                        BigButton(tr(R.string.wolf_save), acc) { r.heal(true); changed() }
                        TextButton(onClick = { r.heal(false); changed() }) { Text(tr(R.string.wolf_skip)) }
                    }
                    WolfPhase.DAWN -> {
                        WolfCard(tr(R.string.wolf_day, r.night), tr(R.string.wolf_dawn))
                        Deaths(r, deaths)
                        BigButton(tr(R.string.wolf_discuss), acc) { r.next(); deaths = emptyList(); changed() }
                    }
                    WolfPhase.DISCUSS -> {
                        WolfCard(tr(R.string.wolf_discuss), tr(R.string.wolf_discuss_hint))
                        BigButton(tr(R.string.wolf_to_vote), acc) { r.next(); changed() }
                    }
                    WolfPhase.VOTE -> {
                        WolfCard(tr(if (r.targets.size < r.alive.size) R.string.wolf_runoff_title else R.string.wolf_votes), tr(R.string.wolf_vote_hint))
                        val tally = remember { mutableStateMapOf<Int, Int>() }
                        val remaining = r.alive.size - tally.values.sum()
                        r.targets.forEach { i ->
                            val votes = tally[i] ?: 0
                            StepperRow(tr(R.string.player_n, i + 1), votes, 0, votes + remaining) { tally[i] = it }
                        }
                        BigButton(tr(R.string.wolf_confirm_vote), acc, enabled = remaining == 0) { r.vote(tally.toMap()); changed() }
                    }
                    WolfPhase.NIGHT_READY -> {
                        Deaths(r, deaths)
                        BigButton(tr(R.string.wolf_next_night), acc) { deaths = emptyList(); r.next(); changed() }
                    }
                    WolfPhase.OVER -> {
                        WolfCard(tr(when (r.winner) {
                            WolfWinner.VILLAGE -> R.string.wolf_village_wins
                            WolfWinner.WOLVES -> R.string.wolf_wolves_win
                            else -> R.string.wolf_draw
                        }), "")
                        Deaths(r, deaths)
                        BigButton(tr(R.string.to_setup), acc) { round = null }
                    }
                }
            }
        }
    }
    if (exit) AlertDialog(onDismissRequest = { exit = false }, title = { Text(tr(R.string.wolf_exit_title)) },
        confirmButton = { TextButton(onClick = onExit) { Text(tr(R.string.wolf_exit)) } },
        dismissButton = { TextButton(onClick = { exit = false }) { Text(tr(R.string.wolf_back_game)) } })
}

@Composable
private fun WolfPage(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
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
private fun Deaths(r: WolfRound, deaths: List<Int>) {
    if (deaths.isEmpty()) Text(tr(R.string.wolf_no_death))
    for (i in deaths) Text(tr(R.string.player_n, i + 1) + " · " + roleName(r.roles[i]))
}
