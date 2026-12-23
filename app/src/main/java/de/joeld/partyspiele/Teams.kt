package de.joeld.partyspiele

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Score of a running two-team game. */
abstract class TeamMatch(first: List<Int>) {
    protected var start by mutableStateOf(first)
    var scores by mutableStateOf(first)
        protected set
    var team by mutableStateOf(0)
        protected set
    var winner by mutableStateOf<Int?>(null)
        protected set

    protected fun leader(): Int? = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1

    /** Nothing played yet, so there is nothing to reset. */
    val fresh: Boolean get() = scores == start && team == 0 && winner == null

    open fun reset() {
        scores = start
        team = 0
        winner = null
    }
}

/** Both teams get the same number of turns, a draw goes on. */
class TabuMatch : TeamMatch(listOf(0, 0)) {
    fun finish(points: Int, goal: Int) {
        check(winner == null)
        scores = scores.mapIndexed { i, s -> if (i == team) s + points else s }
        if (team == 1 && scores.max() >= goal) winner = leader()
        team = 1 - team
    }
}

/** With [head] the second team starts with one point, as in the board game. */
class WaveMatch(head: Boolean = false) : TeamMatch(listOf(0, if (head) 1 else 0)) {
    /** A running game keeps its score; the change then counts from the next reset. */
    fun headStart(on: Boolean) {
        val untouched = fresh
        start = listOf(0, if (on) 1 else 0)
        if (untouched) reset()
    }

    private var sudden = 0

    /** The same team plays again: four points and still behind. */
    var bonus by mutableStateOf(false)
        private set

    fun finish(points: Int, sideCorrect: Boolean, goal: Int) {
        check(winner == null)
        scores = scores.mapIndexed { i, s -> s + if (i == team) points else if (sideCorrect && points != 4) 1 else 0 }
        if (sudden > 0) sudden--
        if (sudden == 0 && scores.max() >= goal) {
            winner = leader()
            // Level at the goal: one more turn each.
            if (winner == null) sudden = 2
        }
        bonus = points == 4 && winner == null && sudden == 0 && scores[team] < scores[1 - team]
        if (!bonus) team = 1 - team
    }

    override fun reset() {
        super.reset()
        sudden = 0
        bonus = false
    }
}

/** With the timer every guessed term counts; with the stopwatch the faster team of a pair of turns gets one point. */
class PanMatch : TeamMatch(listOf(0, 0)) {
    /** Time team 2 has to beat. */
    var beat by mutableStateOf<Long?>(null)
        private set

    /** Both times of the last finished stopwatch pair. */
    var times by mutableStateOf<Pair<Long, Long>?>(null)
        private set

    fun finish(points: Int, goal: Int) {
        check(winner == null)
        beat = null
        times = null
        add(team, points)
        next(goal)
    }

    fun finishWatch(ms: Long, goal: Int) {
        check(winner == null)
        val first = beat
        if (team == 0) {
            beat = ms
            times = null
        } else {
            beat = null
            times = first?.let { it to ms }
            if (first != null && first != ms) add(if (first < ms) 0 else 1, 1)
        }
        next(goal)
    }

    private fun add(to: Int, points: Int) {
        scores = scores.mapIndexed { i, s -> if (i == to) s + points else s }
    }

    private fun next(goal: Int) {
        if (team == 1 && scores.max() >= goal) winner = leader()
        team = 1 - team
    }

    override fun reset() {
        super.reset()
        beat = null
        times = null
    }
}

/** Kept while the app runs, so a look at another game does not lose the score. */
object Matches {
    val tabu = TabuMatch()
    val wave = WaveMatch(Prefs.waveHead.value)
    val pan = PanMatch()
}

@Composable
fun ScoreBoard(match: TeamMatch, acc: Accent, active: Int?) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (i in 0..1) {
            val on = active == i
            Column(
                Modifier.weight(1f)
                    .playCard(if (on) acc.fill else cs.surfaceContainerHigh, if (on) Ink else cs.onSurfaceVariant)
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val color = if (on) Ink else cs.onSurface
                Text(tr(R.string.team_n, i + 1), color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${match.scores[i]}", color = color, fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

/** Asks once more, so a stray tap does not wipe the score. */
@Composable
private fun ResetButton(onReset: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) {
        if (sure) {
            delay(3000)
            sure = false
        }
    }
    SoftButton(tr(if (sure) R.string.reset_sure else R.string.reset_score), icon = if (sure) null else AppIcons.Refresh) {
        if (sure) onReset() else sure = true
    }
}

/** Between two rounds: score, whose turn it is, how it works. */
@Composable
fun TeamReady(match: TeamMatch, acc: Accent, turn: String, how: String, onStart: () -> Unit) {
    val won = match.winner
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(4.dp))
        ScoreBoard(match, acc, won ?: match.team)
        if (won == null && !match.fresh) {
            Spacer(Modifier.height(12.dp))
            ResetButton { match.reset() }
        }
        Spacer(Modifier.weight(1f))
        ArtImage(acc.art, acc.text, MaterialTheme.colorScheme.background, 130.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            if (won != null) tr(R.string.team_wins, won + 1) else turn,
            color = acc.text,
            fontSize = 40.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        if (won == null) {
            Spacer(Modifier.height(10.dp))
            Text(how, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        BigButton(tr(if (won != null) R.string.new_game else R.string.start), acc, onClick = { if (won != null) match.reset() else onStart() })
        Spacer(Modifier.height(12.dp))
    }
}

/** Start screen of a team game played without points. */
@Composable
fun FreeReady(acc: Accent, how: String, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        ArtImage(acc.art, acc.text, MaterialTheme.colorScheme.background, 170.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            how,
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.start), acc, onClick = onStart)
        Spacer(Modifier.height(12.dp))
    }
}
