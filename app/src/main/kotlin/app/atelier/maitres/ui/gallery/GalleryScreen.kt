package app.atelier.maitres.ui.gallery

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import app.atelier.maitres.data.Exhibition
import app.atelier.maitres.data.Exhibitions
import app.atelier.maitres.data.GalleryImage
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.data.PaintingStats
import app.atelier.maitres.ui.labelRes
import app.atelier.maitres.ui.play.DiceFace
import app.atelier.maitres.ui.play.FlameChip
import app.atelier.maitres.ui.play.LockIcon
import app.atelier.maitres.ui.play.RankBadge
import app.atelier.maitres.ui.play.Star
import app.atelier.maitres.ui.play.Stars
import app.atelier.maitres.ui.play.XpBar
import app.atelier.maitres.ui.play.dottedPaper
import app.atelier.maitres.ui.play.emphasized
import app.atelier.maitres.ui.play.flatShadow
import app.atelier.maitres.ui.play.formatCount
import app.atelier.maitres.ui.play.rankNames
import app.atelier.maitres.ui.studio.MusicVolumeSlider
import app.atelier.maitres.ui.theme.CartelStyle
import app.atelier.maitres.ui.theme.Caveat
import app.atelier.maitres.ui.theme.Fraunces
import app.atelier.maitres.ui.theme.HandStyle
import app.atelier.maitres.ui.theme.LocalPlayColors
import app.atelier.maitres.ui.theme.Play
import app.atelier.maitres.ui.theme.PlayTitle
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.drawWithContent
import app.atelier.maitres.core.Era
import app.atelier.maitres.data.PaintingStatus

/** Les filtres de la galerie, d'après où en est chaque toile. */
enum class GalleryFilter { ALL, TODO, STARTED, FINISHED }

/** Le nom d'une époque, pour les filtres. */
val Era.labelRes: Int
    get() = when (this) {
        Era.IMPRESSIONNISME -> R.string.era_impressionnisme
        Era.POSTIMPRESSIONNISME -> R.string.era_postimpressionnisme
        Era.JAPON -> R.string.era_japon
        Era.RENAISSANCE -> R.string.era_renaissance
        Era.ROMANTISME -> R.string.era_romantisme
        Era.EXPRESSIONNISME -> R.string.era_expressionnisme
        Era.AMERIQUE -> R.string.era_amerique
    }

/**
 * L'onglet des toiles : des filtres (à peindre, en cours, finies) et les époques, « peindre ma
 * photo » en première case, puis les toiles du joueur. Les toiles encore emballées sont
 * rangées ensemble à la fin, avec la prochaine à gagner.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    repository: PaintingRepository,
    career: Career,
    onChoose: (Painting) -> Unit,
    onDelete: (Painting) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val paintings by repository.paintings.collectAsState()
    val statsVersion by repository.statsVersion.collectAsState()
    val state by career.state.collectAsState()
    val colors = LocalPlayColors.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val importFailed = stringResource(R.string.import_failed)
    val names = rankNames()
    var filter by rememberSaveable { mutableStateOf(GalleryFilter.ALL) }
    var era by rememberSaveable { mutableStateOf<Era?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { repository.import(uri) }
                .onSuccess { onChoose(it) }
                .onFailure { snackbar.showSnackbar(importFailed) }
        }
    }

    val statuses = remember(paintings, statsVersion) { paintings.associate { it.id to repository.status(it) } }
    val unlocked = paintings.filter { career.isUnlocked(it) }
    val locked = paintings.filter { !career.isUnlocked(it) }.sortedBy { it.unlockRank }
    val eras = remember(paintings) { Era.entries.filter { e -> paintings.any { !it.isImported && it.era == e } } }
    fun keep(p: Painting): Boolean {
        if (era != null && (p.isImported || p.era != era)) return false
        return when (filter) {
            GalleryFilter.ALL -> true
            GalleryFilter.TODO -> statuses[p.id] == PaintingStatus.NEW
            GalleryFilter.STARTED -> statuses[p.id] == PaintingStatus.STARTED
            GalleryFilter.FINISHED -> statuses[p.id] == PaintingStatus.FINISHED
        }
    }
    val shown = unlocked.filter(::keep)
    val lockedShown = if (filter == GalleryFilter.ALL || filter == GalleryFilter.TODO) locked.filter(::keep) else emptyList()
    val finished = statuses.values.count { it == PaintingStatus.FINISHED }

    Scaffold(
        modifier = Modifier.fillMaxSize().dottedPaper(colors),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalItemSpacing = 16.dp,
        ) {
            item(key = "title", span = StaggeredGridItemSpan.FullLine) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.gallery_title),
                        style = PlayTitle.copy(fontSize = 28.sp, lineHeight = 30.sp),
                        color = colors.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.gallery_count, finished, paintings.size),
                        style = HandStyle,
                        color = colors.kraft,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsButton(onSettings)
                }
            }
            item(key = "filters", span = StaggeredGridItemSpan.FullLine) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val labels = listOf(R.string.filter_all, R.string.filter_todo, R.string.filter_started, R.string.filter_done)
                        GalleryFilter.entries.forEach { f ->
                            val count = when (f) {
                                GalleryFilter.ALL -> null
                                GalleryFilter.TODO -> statuses.values.count { it == PaintingStatus.NEW }
                                GalleryFilter.STARTED -> statuses.values.count { it == PaintingStatus.STARTED }
                                GalleryFilter.FINISHED -> finished
                            }
                            val label = stringResource(labels[f.ordinal])
                            Chip(if (count != null && count > 0) "$label $count" else label, selected = filter == f, strong = true) { filter = f }
                        }
                    }
                    if (eras.size > 1) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.filter_all_eras), selected = era == null, strong = false) { era = null }
                            eras.forEach { e -> Chip(stringResource(e.labelRes), selected = era == e, strong = false) { era = if (era == e) null else e } }
                        }
                    }
                }
            }
            item(key = "import") {
                ImportTile(Modifier.animateItem()) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            items(shown, key = { it.id }) { painting ->
                // statsVersion force la relecture des étoiles après chaque sauvegarde.
                val won = remember(painting.id, statsVersion) { career.stars(painting) }
                Polaroid(
                    painting = painting,
                    repository = repository,
                    won = won,
                    onClick = { onChoose(painting) },
                    onLongClick = { if (painting.isImported) onDelete(painting) },
                    modifier = Modifier.animateItem(),
                )
            }
            if (shown.isEmpty()) {
                item(key = "empty", span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        stringResource(R.string.filter_empty),
                        style = HandStyle,
                        color = colors.kraft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                }
            }
            if (lockedShown.isNotEmpty()) {
                item(key = "locked", span = StaggeredGridItemSpan.FullLine) {
                    val next = lockedShown.first()
                    val missing = (Career.RANK_AT[next.unlockRank] - state.touches).coerceAtLeast(1)
                    Column(Modifier.padding(top = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LockIcon(colors.ink, 22.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.locked_section, lockedShown.size),
                                fontFamily = Fraunces,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                color = colors.ink,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        Text(
                            stringResource(R.string.locked_next, next.title, formatCount(missing)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.kraft,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                items(lockedShown, key = { "locked_" + it.id }) { painting ->
                    LockedPolaroid(painting, names[painting.unlockRank], Modifier.animateItem()) { onChoose(painting) }
                }
            }
        }
    }
}

/** Le bouton rond des réglages, en haut de l'accueil et des toiles. */
@Composable
fun SettingsButton(onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    Box(
        Modifier
            .size(48.dp)
            .padding(2.dp)
            .clip(CircleShape)
            .background(colors.polaroid)
            .border(2.dp, colors.ink, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings), tint = colors.ink, modifier = Modifier.size(22.dp))
    }
}

/** Une pastille de filtre : encre pleine quand elle est choisie. */
@Composable
private fun Chip(label: String, selected: Boolean, strong: Boolean, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val shape = RoundedCornerShape(18.dp)
    Text(
        label,
        fontSize = 14.sp,
        fontWeight = if (strong || selected) FontWeight.Bold else FontWeight.SemiBold,
        color = when {
            selected -> colors.polaroid
            strong -> colors.ink
            else -> colors.kraft
        },
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) colors.ink else colors.polaroid)
            .border(2.dp, if (selected || strong) colors.ink else colors.dots, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** « Peindre ma photo » : la première case, en pointillés, comme un emplacement vide sur la table. */
@Composable
private fun ImportTile(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val shape = RoundedCornerShape(6.dp)
    val label = stringResource(R.string.import_title)
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .aspectRatio(0.82f)
            .clip(shape)
            .background(colors.polaroid.copy(alpha = 0.55f))
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    colors.kraft,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx())),
                    ),
                )
            }
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = colors.kraft, modifier = Modifier.size(38.dp))
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.import_photo), style = HandStyle, color = colors.kraft, textAlign = TextAlign.Center)
    }
}

/** Petite inclinaison stable par toile, pour l'effet « photos posées sur la table ». */
private fun tiltOf(id: String): Float = ((abs(id.hashCode()) % 7) - 3) * 0.3f

/**
 * L'image d'une toile dans la galerie : esquisse sépia tant qu'elle n'est pas commencée, la
 * toile du joueur en cours de route, l'original en couleurs une fois finie. Relue après
 * chaque sauvegarde.
 */
@Composable
internal fun rememberThumbnail(painting: Painting, repository: PaintingRepository): State<GalleryImage?> {
    val version by repository.statsVersion.collectAsState()
    return produceState<GalleryImage?>(null, painting.id, version) {
        value = runCatching { repository.galleryImage(painting) }.getOrNull()
    }
}

/** L'image de la galerie, en sépia quand la toile n'est encore qu'une esquisse à peindre. */
@Composable
internal fun GalleryPicture(image: GalleryImage, modifier: Modifier) {
    val sepia by animateFloatAsState(if (image.sketch) 1f else 0f, tween(600), label = "sepia")
    Image(
        bitmap = remember(image.bitmap) { image.bitmap.asImageBitmap() },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = if (sepia > 0f) ColorFilter.colorMatrix(sepiaMatrix(sepia)) else null,
        modifier = modifier,
    )
}

/** Une toile disponible, en polaroïd : photo, scotch, légende manuscrite et trois étoiles. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Polaroid(
    painting: Painting,
    repository: PaintingRepository,
    won: List<Boolean>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPlayColors.current
    val thumbnail by rememberThumbnail(painting, repository)
    val look = thumbnail
    val started = look?.started ?: false
    val count = won.count { it }
    val starsText = stringResource(R.string.stars_label, count)

    Box(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .rotate(tiltOf(painting.id))
                .flatShadow(Play.Ink.copy(alpha = 0.16f), 3.dp, 5.dp, 3.dp)
                .background(colors.polaroid, RoundedCornerShape(3.dp))
                .clip(RoundedCornerShape(3.dp))
                .combinedClickable(
                    onClickLabel = stringResource(R.string.action_choose_level),
                    onLongClickLabel = if (painting.isImported) stringResource(R.string.remove_image) else null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .semantics(mergeDescendants = true) { contentDescription = "${painting.title}, ${painting.artist}, $starsText" }
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
        ) {
            val image = thumbnail
            if (image != null) {
                val bitmap = image.bitmap
                GalleryPicture(image, Modifier.fillMaxWidth().aspectRatio((bitmap.width.toFloat() / bitmap.height).coerceIn(0.7f, 1.4f)))
            } else {
                Spacer(Modifier.fillMaxWidth().aspectRatio(0.85f).background(colors.dots))
            }
            Text(
                painting.title,
                fontFamily = Caveat,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                lineHeight = 19.sp,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Stars(won, colors.kraft, 15.dp)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        count == 3 -> stringResource(R.string.cap_done)
                        look == null -> ""
                        !started -> stringResource(R.string.cap_new)
                        look.percent > 0 -> stringResource(R.string.percent, look.percent)
                        else -> ""
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (count == 3) Play.Coral else colors.kraft,
                )
            }
        }
        Tape(Modifier.align(Alignment.TopCenter))
    }
}

/** Bout de scotch jaune en travers du haut de la photo. */
@Composable
private fun Tape(modifier: Modifier = Modifier) {
    Box(
        modifier
            .offset(y = (-6).dp)
            .rotate(-4f)
            .size(width = 56.dp, height = 18.dp)
            .background(Play.Sun.copy(alpha = 0.72f)),
    )
}

/** Une toile encore emballée : papier kraft rayé et cadenas, avec le rang qui la déballe. */
@Composable
private fun LockedPolaroid(painting: Painting, rankName: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val caption = stringResource(R.string.locked_cap, rankName)
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .rotate(tiltOf(painting.id))
            .flatShadow(Play.Ink.copy(alpha = 0.12f), 3.dp, 5.dp, 3.dp)
            .background(colors.polaroid, RoundedCornerShape(3.dp))
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = caption }
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.85f)
                .background(colors.kraft.copy(alpha = 0.35f))
                .drawWithContent {
                    // Rayures diagonales du papier d'emballage.
                    val step = 14.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            colors.kraft.copy(alpha = 0.28f),
                            Offset(x, size.height),
                            Offset(x + size.height, 0f),
                            strokeWidth = 5.dp.toPx(),
                        )
                        x += step
                    }
                    drawContent()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(52.dp).background(colors.polaroid, CircleShape).border(2.5.dp, colors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) { LockIcon(colors.ink) }
        }
        Text(
            caption,
            fontFamily = Caveat,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            lineHeight = 18.sp,
            color = colors.kraft,
            maxLines = 2,
            modifier = Modifier.padding(top = 8.dp).widthIn(max = 220.dp),
        )
    }
}


/** Interpolation entre l'image d'origine (0) et un sépia délavé (1). */
internal fun sepiaMatrix(amount: Float): ColorMatrix {
    val a = amount.coerceIn(0f, 1f)
    val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    // Sépia léger, éclairci vers le papier pour évoquer une esquisse.
    val sepia = floatArrayOf(
        0.33f, 0.52f, 0.13f, 0f, 30f,
        0.30f, 0.47f, 0.12f, 0f, 26f,
        0.24f, 0.37f, 0.09f, 0f, 22f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorMatrix(FloatArray(20) { i -> identity[i] + (sepia[i] - identity[i]) * a })
}
