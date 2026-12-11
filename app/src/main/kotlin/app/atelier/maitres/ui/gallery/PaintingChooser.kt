package app.atelier.maitres.ui.gallery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.maitres.R
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.data.Career
import app.atelier.maitres.data.Matter
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.data.PaintingStats
import app.atelier.maitres.ui.labelRes
import app.atelier.maitres.ui.play.LockIcon
import app.atelier.maitres.ui.play.Star
import app.atelier.maitres.ui.play.flatShadow
import app.atelier.maitres.ui.play.formatCount
import app.atelier.maitres.ui.play.rankNames
import app.atelier.maitres.ui.studio.drawMatter
import app.atelier.maitres.ui.studio.labelRes
import app.atelier.maitres.ui.theme.CartelStyle
import app.atelier.maitres.ui.theme.Fraunces
import app.atelier.maitres.ui.theme.HandStyle
import app.atelier.maitres.ui.theme.LocalPlayColors
import app.atelier.maitres.ui.theme.Play
import kotlinx.coroutines.launch

/**
 * Ce qui s'ouvre quand on touche une toile, où qu'elle soit (accueil, toiles, expo) : le
 * cadenas et le rang à atteindre si elle est encore emballée, sinon le choix du niveau et de
 * la matière, juste avant de peindre.
 */
@Composable
fun PaintingChooser(
    painting: Painting,
    repository: PaintingRepository,
    career: Career,
    onDismiss: () -> Unit,
    onOpen: (Painting, Difficulty) -> Unit,
) {
    val state by career.state.collectAsState()
    val statsVersion by repository.statsVersion.collectAsState()
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val names = rankNames()

    when {
        deleting -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.remove_title, painting.title)) },
            text = { Text(stringResource(R.string.remove_text)) },
            confirmButton = {
                TextButton(onClick = {
                    onDismiss()
                    scope.launch { repository.delete(painting) }
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        !career.isUnlocked(painting) -> {
            val missing = Career.RANK_AT[painting.unlockRank] - state.touches
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { LockIcon(Play.Coral) },
                title = { Text(stringResource(R.string.locked_title)) },
                text = { Text(stringResource(R.string.locked_text, names[painting.unlockRank], formatCount(missing.coerceAtLeast(1)))) },
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
            )
        }
        else -> LevelSheet(
            painting = painting,
            repository = repository,
            career = career,
            stats = remember(painting.id, statsVersion) { repository.stats(painting) },
            last = remember(painting.id, statsVersion) { repository.lastDifficulty(painting) },
            onDismiss = onDismiss,
            onChoose = { difficulty ->
                onDismiss()
                onOpen(painting, difficulty)
            },
            onDelete = if (painting.isImported) ({ deleting = true }) else null,
        )
    }
}

/** La suppression d'une image importée, demandée d'un appui long sur son polaroïd. */
@Composable
fun DeleteImportDialog(painting: Painting, repository: PaintingRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
        title = { Text(stringResource(R.string.remove_title, painting.title)) },
        text = { Text(stringResource(R.string.remove_text)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                scope.launch { repository.delete(painting) }
            }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LevelSheet(
    painting: Painting,
    repository: PaintingRepository,
    career: Career,
    stats: List<PaintingStats>,
    last: Difficulty?,
    onDismiss: () -> Unit,
    onChoose: (Difficulty) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = LocalPlayColors.current
    // Le niveau d'hier reste choisi : un seul toucher sur « Peindre ! » suffit.
    var level by remember { mutableStateOf(last ?: if (career.touches < Career.RANK_AT[1]) Difficulty.FACILE else Difficulty.NORMAL) }
    var matter by remember { mutableStateOf(career.matter) }
    val thumbnail by rememberThumbnail(painting, repository)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(2.5.dp, colors.ink, RoundedCornerShape(8.dp))
                        .background(colors.dots),
                ) {
                    thumbnail?.let { GalleryPicture(it, Modifier.size(88.dp)) }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        painting.title,
                        fontFamily = Fraunces,
                        fontWeight = FontWeight.Black,
                        fontSize = 21.sp,
                        lineHeight = 23.sp,
                        color = colors.ink,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        listOf(painting.artist, painting.year).filter { it.isNotBlank() }.joinToString(" · "),
                        style = CartelStyle,
                        color = colors.kraft,
                    )
                }
            }
            if (painting.note.isNotBlank()) {
                Text(
                    painting.note,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = colors.ink,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Text("1. " + stringResource(R.string.choose_level), style = HandStyle, color = colors.ink, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { d ->
                    LevelCard(d, stats.firstOrNull { it.difficulty == d }, selected = d == level, modifier = Modifier.weight(1f)) { level = d }
                }
            }

            Text("2. " + stringResource(R.string.matter_title), style = HandStyle, color = colors.ink, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Matter.entries.forEach { m ->
                    MatterCard(m, selected = m == matter, modifier = Modifier.weight(1f)) { matter = m }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                stringResource(R.string.paint_go),
                color = Color.White,
                fontFamily = Fraunces,
                fontWeight = FontWeight.Black,
                fontSize = 21.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(0.8f)
                    .flatShadow(Play.Ink, 3.dp, 4.dp, 28.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Play.Coral)
                    .border(2.5.dp, Play.Ink, RoundedCornerShape(28.dp))
                    .selectable(selected = false, role = Role.Button) {
                        career.matter = matter
                        onChoose(level)
                    }
                    .padding(vertical = 14.dp),
            )
            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.remove_image))
                }
            }
        }
    }
}

/** Un niveau : son étoile, son nom, ses couleurs, et où en est le joueur. */
@Composable
private fun LevelCard(difficulty: Difficulty, stat: PaintingStats?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .heightIn(min = 104.dp)
            .then(if (selected) Modifier.flatShadow(Play.Ink, 2.dp, 3.dp, 14.dp) else Modifier)
            .clip(shape)
            .background(if (selected) Play.Sun else colors.polaroid)
            .border(2.5.dp, if (selected) Play.Ink else colors.dots, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ink = if (selected) Play.Ink else colors.ink
        Star(difficulty, stat?.isComplete == true, ink, 22.dp)
        Text(
            stringResource(difficulty.labelRes),
            fontFamily = Fraunces,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
            color = ink,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            stringResource(R.string.level_colours, difficulty.colorCount),
            fontSize = 12.sp,
            color = if (selected) Play.Ink else colors.kraft,
            textAlign = TextAlign.Center,
        )
        if (stat != null && stat.faithful > 0) {
            Text(
                if (stat.isComplete) stringResource(R.string.finished)
                else stringResource(R.string.percent, (stat.fraction * 100).toInt()),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Play.Coral,
            )
        }
    }
}

/** Une matière : l'échantillon peint et son nom. */
@Composable
private fun MatterCard(matter: Matter, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(colors.polaroid)
            .border(if (selected) 2.5.dp else 1.5.dp, if (selected) colors.ink else colors.dots, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(6.dp))) { drawMatter(matter, MATTER_SAMPLE) }
        Text(
            stringResource(matter.labelRes),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = colors.ink,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private val MATTER_SAMPLE = Color(0xFF2B5BA8)
