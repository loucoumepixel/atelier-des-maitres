package app.atelier.maitres.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.maitres.R
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.data.Career
import app.atelier.maitres.data.Exhibitions
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.ui.gallery.GalleryPicture
import app.atelier.maitres.ui.gallery.SettingsButton
import app.atelier.maitres.ui.gallery.rememberThumbnail
import app.atelier.maitres.ui.labelRes
import app.atelier.maitres.ui.play.DiceFace
import app.atelier.maitres.ui.play.FlameChip
import app.atelier.maitres.ui.play.RankBadge
import app.atelier.maitres.ui.play.XpBar
import app.atelier.maitres.ui.play.dottedPaper
import app.atelier.maitres.ui.play.emphasized
import app.atelier.maitres.ui.play.flatShadow
import app.atelier.maitres.ui.play.formatCount
import app.atelier.maitres.ui.play.rankNames
import app.atelier.maitres.ui.theme.Fraunces
import app.atelier.maitres.ui.theme.HandStyle
import app.atelier.maitres.ui.theme.LocalPlayColors
import app.atelier.maitres.ui.theme.Play
import app.atelier.maitres.ui.theme.PlayTitle
import java.time.LocalDate

/**
 * L'accueil du jeu : le rang et la série, la toile en cours à reprendre d'un toucher, la toile
 * du jour, le dé et l'exposition du mois. Tout tient sans faire défiler sur un téléphone.
 */
@Composable
fun HomeScreen(
    repository: PaintingRepository,
    career: Career,
    onOpen: (Painting, Difficulty) -> Unit,
    onChoose: (Painting) -> Unit,
    onJournal: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = LocalPlayColors.current
    val paintings by repository.paintings.collectAsState()
    val statsVersion by repository.statsVersion.collectAsState()
    val state by career.state.collectAsState()
    val names = rankNames()
    val resume = remember(paintings, statsVersion) { repository.lastPlayed() }
    val daily = remember(paintings, statsVersion, LocalDate.now()) { career.daily(paintings) }

    fun surprise() {
        val pool = paintings.filter { career.isUnlocked(it) }
        val painting = pool.randomOrNull() ?: return
        val won = career.stars(painting)
        val difficulty = Difficulty.entries.filterIndexed { i, _ -> !won[i] }.randomOrNull() ?: Difficulty.entries.random()
        onOpen(painting, difficulty)
    }

    Column(
        Modifier
            .fillMaxSize()
            .dottedPaper(colors)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.widthIn(max = 600.dp).align(Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallTitle(Modifier.weight(1f))
                SettingsButton(onSettings)
            }
            RankCard(state.touches, career.streak, career.paintedToday, names, onJournal)

            if (resume != null) {
                Text(stringResource(R.string.home_continue_q), style = HandStyle.copy(fontSize = 22.sp), color = colors.kraft)
                ContinueCard(resume.first, resume.second, repository) { onOpen(resume.first, resume.second) }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (daily != null) DailyTile(daily, repository, Modifier.weight(1.3f).fillMaxHeight()) { onChoose(daily) }
                    DiceTile(Modifier.weight(1f).fillMaxHeight(), ::surprise)
                }
            } else {
                Text(
                    emphasized(R.string.gallery_q, R.string.gallery_q_em),
                    style = PlayTitle.copy(fontSize = 26.sp, lineHeight = 28.sp),
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                if (daily != null) DailyBig(daily, repository) { onChoose(daily) }
                DiceTile(Modifier.fillMaxWidth().height(84.dp), ::surprise)
            }
            ExpoStrip(paintings, repository, career, statsVersion, onChoose)
        }
    }
}

/** « Atelier des Maîtres », en petit, comme l'enseigne de l'accueil. */
@Composable
private fun SmallTitle(modifier: Modifier = Modifier) {
    val colors = LocalPlayColors.current
    val name = stringResource(R.string.app_name)
    Row(modifier.semantics(mergeDescendants = true) { heading(); contentDescription = name }, verticalAlignment = Alignment.Bottom) {
        Text("Atelier", fontFamily = Fraunces, fontWeight = FontWeight.Black, fontSize = 22.sp, color = colors.ink)
        Text(" des ", style = HandStyle.copy(fontSize = 20.sp), color = colors.kraft)
        Text("Maîtres", fontFamily = Fraunces, fontWeight = FontWeight.Black, fontSize = 22.sp, color = Play.Coral)
    }
}

/** Le modelé commun des cartes de l'accueil : papier, liseré d'encre et ombre d'autocollant. */
@Composable
private fun Modifier.card(background: Color = LocalPlayColors.current.polaroid): Modifier {
    val shape = RoundedCornerShape(14.dp)
    return this
        .flatShadow(Play.Ink, 3.dp, 4.dp, 14.dp)
        .clip(shape)
        .background(background)
        .border(2.5.dp, if (background == LocalPlayColors.current.polaroid) LocalPlayColors.current.ink else Play.Ink, shape)
}

/** Rang, série de jours et barre de progression vers le rang suivant. La flamme ouvre le carnet. */
@Composable
private fun RankCard(touches: Int, streak: Int, paintedToday: Boolean, names: Array<String>, onJournal: () -> Unit) {
    val colors = LocalPlayColors.current
    val rank = Career.rankOf(touches)
    val (fraction, next) = Career.progress(touches)
    val streakLabel = stringResource(if (paintedToday) R.string.streak_kept else R.string.streak_hint)
    Row(Modifier.fillMaxWidth().card().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RankBadge(46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    names[rank],
                    fontFamily = Fraunces,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                FlameChip(
                    streak,
                    paintedToday,
                    colors.kraft,
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onJournal)
                        .semantics { contentDescription = streakLabel },
                )
            }
            XpBar(fraction, colors.ink, Modifier.padding(top = 4.dp))
            Text(
                if (next == null) stringResource(R.string.max_rank)
                else stringResource(R.string.next_rank, names[rank + 1], formatCount(next)),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.kraft,
            )
        }
    }
}

/** La toile en cours, en grand, avec son niveau, son avancement et « Continuer ». */
@Composable
private fun ContinueCard(painting: Painting, difficulty: Difficulty, repository: PaintingRepository, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val thumbnail by rememberThumbnail(painting, repository)
    val action = stringResource(R.string.continue_painting)
    Column(
        Modifier
            .fillMaxWidth()
            .card()
            .clickable(role = Role.Button, onClickLabel = action, onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(colors.dots)) {
            thumbnail?.let { GalleryPicture(it, Modifier.fillMaxSize()) }
            val percent = thumbnail?.percent ?: 0
            Text(
                stringResource(difficulty.labelRes) + if (percent > 0) " · " + stringResource(R.string.percent, percent) else "",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Play.Ink,
                modifier = Modifier
                    .padding(10.dp)
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .border(2.dp, Play.Ink, RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    painting.title,
                    fontFamily = Fraunces,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(painting.artist, painting.year).filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 12.sp,
                    color = colors.kraft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "$action ▸",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                modifier = Modifier
                    .flatShadow(Play.Ink, 2.dp, 3.dp, 22.dp)
                    .background(Play.Coral, RoundedCornerShape(22.dp))
                    .border(2.5.dp, Play.Ink, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

/** La toile du jour en vignette, avec son tampon « ×2 ». */
@Composable
private fun DailyTile(painting: Painting, repository: PaintingRepository, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val thumbnail by rememberThumbnail(painting, repository)
    Box(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .card()
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_choose_level), onClick = onClick),
        ) {
            Box(Modifier.fillMaxWidth().height(84.dp).background(colors.dots)) {
                thumbnail?.let { GalleryPicture(it, Modifier.fillMaxSize()) }
            }
            Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                Text(stringResource(R.string.daily), style = HandStyle.copy(fontSize = 17.sp, lineHeight = 17.sp), color = Play.Coral)
                Text(
                    painting.title,
                    fontFamily = Fraunces,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DoubleStamp(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp), 40.dp)
    }
}

/** La toile du jour en grand, quand il n'y a rien à reprendre. */
@Composable
private fun DailyBig(painting: Painting, repository: PaintingRepository, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val thumbnail by rememberThumbnail(painting, repository)
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .card()
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_choose_level), onClick = onClick),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(colors.dots)) {
                thumbnail?.let { GalleryPicture(it, Modifier.fillMaxSize()) }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.daily), style = HandStyle, color = Play.Coral)
                    Text(
                        painting.title,
                        fontFamily = Fraunces,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    stringResource(R.string.paint_now),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .flatShadow(Play.Ink, 2.dp, 3.dp, 22.dp)
                        .background(Play.Coral, RoundedCornerShape(22.dp))
                        .border(2.5.dp, Play.Ink, RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        DoubleStamp(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp), 52.dp)
    }
}

@Composable
private fun DoubleStamp(modifier: Modifier, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier
            .rotate(12f)
            .size(size)
            .background(Play.Sun, CircleShape)
            .border(2.5.dp, Play.Ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("×2", fontFamily = Fraunces, fontWeight = FontWeight.Black, fontSize = (size.value * 0.36f).sp, color = Play.Ink)
    }
}

/** Le dé « Surprends-moi » : une toile et un niveau au hasard. */
@Composable
private fun DiceTile(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.surprise_label)
    Column(
        modifier
            .card(Play.Sun)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DiceFace(Modifier.size(44.dp))
        Text(
            stringResource(R.string.surprise),
            fontFamily = Fraunces,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            color = Play.Ink,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** L'exposition du mois, en bandeau : thème, jours restants, progression et ses trois toiles. */
@Composable
private fun ExpoStrip(
    paintings: List<Painting>,
    repository: PaintingRepository,
    career: Career,
    statsVersion: Int,
    onChoose: (Painting) -> Unit,
) {
    val expo = remember(LocalDate.now().monthValue) { Exhibitions.current() }
    val done = remember(statsVersion, expo) { career.exhibitionDone() }
    val shown = expo.paintings.mapNotNull { id -> paintings.firstOrNull { it.id == id } }
    if (shown.isEmpty()) return
    val count = shown.count { it.id in done }
    val days = Exhibitions.daysLeft()
    val next = shown.firstOrNull { it.id !in done } ?: shown.first()
    Row(
        Modifier
            .fillMaxWidth()
            .card(EXPO_TEAL)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_choose_level)) { onChoose(next) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.expo_of_month) + " · " + pluralStringResource(R.plurals.expo_days_left, days, days),
                style = HandStyle.copy(fontSize = 16.sp, lineHeight = 17.sp),
                color = Play.Sun,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(expo.titleRes),
                fontFamily = Fraunces,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            XpBar(count.toFloat() / shown.size, Color.White, Modifier.padding(top = 4.dp))
            Text(
                if (count >= shown.size) stringResource(R.string.expo_complete) else stringResource(R.string.expo_progress, count, shown.size),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            shown.take(3).forEach { p -> ExpoThumb(p, p.id in done, repository) }
        }
    }
}

@Composable
private fun ExpoThumb(painting: Painting, done: Boolean, repository: PaintingRepository) {
    val thumbnail by rememberThumbnail(painting, repository)
    Box(Modifier.size(38.dp).border(2.dp, Color.White).padding(2.dp)) {
        thumbnail?.let { GalleryPicture(it, Modifier.fillMaxSize()) }
        if (done) {
            Text(
                "✓",
                color = Play.Ink,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Play.Sun, CircleShape)
                    .padding(horizontal = 4.dp),
            )
        }
    }
}

private val EXPO_TEAL = Color(0xFF1F5C63)
