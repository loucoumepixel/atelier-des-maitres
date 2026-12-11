package app.atelier.maitres.ui.studio

import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Settings
import app.atelier.maitres.ui.settings.SettingsSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MusicOff
import app.atelier.maitres.ui.theme.Fraunces
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.atelier.maitres.R
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.data.Career
import app.atelier.maitres.data.Matter
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.ui.askForReview
import app.atelier.maitres.ui.labelRes
import app.atelier.maitres.ui.play.ColourDot
import app.atelier.maitres.ui.play.rankNames
import app.atelier.maitres.ui.theme.CartelStyle
import app.atelier.maitres.ui.theme.Play
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Repères des tests du parcours : la toile, et le bouton qui trouve la prochaine zone. */
const val TAG_TOILE = "toile"
const val TAG_TROUVER = "trouver"

@Composable
fun StudioScreen(painting: Painting, difficulty: Difficulty, repository: PaintingRepository, career: Career, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var loadProgress by remember { mutableFloatStateOf(0f) }
    var state by remember { mutableStateOf<StudioState?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(painting.id, difficulty) {
        try {
            career.seedAchievements(repository.paintings.value)
            val loaded = repository.load(painting, difficulty) { loadProgress = it }
            val daily = career.daily(repository.paintings.value)?.id == painting.id
            state = withContext(Dispatchers.Default) { StudioState(loaded, repository, career, daily, scope) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    // Sauvegarde à la sortie de l'écran et quand l'application passe en arrière-plan.
    val current = state
    DisposableEffect(current) { onDispose { current?.saveNow() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state?.saveNow() }
    BackHandler(onBack = onBack)

    when {
        current != null -> Studio(current, career, onBack)
        failed -> LoadingScreen(painting, difficulty, progress = null, onBack = onBack)
        else -> LoadingScreen(painting, difficulty, progress = loadProgress, onBack = onBack)
    }
}

@Composable
private fun Studio(state: StudioState, career: Career, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var peek by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var chooseMatter by remember { mutableStateOf(false) }
    // La toute première toile se fait accompagnée, pas à pas.
    val tour = remember {
        val first = !career.guidedDone && state.session.paintedCount == 0 && career.finishedCount(state.allPaintings) == 0
        // Ou bien le joueur l'a redemandée dans les réglages.
        if (first || career.tourRequested) GuidedTour() else null
    }
    val guiding = tour != null && !tour.finished
    var showHint by remember { mutableStateOf(state.session.paintedCount == 0 && tour == null) }
    val painting = state.loaded.painting
    val context = LocalContext.current
    val view = LocalView.current
    val look = atelierLook()
    // Réglés dans la feuille des réglages, ouverte d'ici comme de l'accueil.
    val soundOn by career.soundFlow.collectAsState()
    val musicOn by career.musicFlow.collectAsState()
    var settings by remember { mutableStateOf(false) }
    var inFront by remember { mutableStateOf(true) }
    val sound = remember { runCatching { StudioSound(context.applicationContext, painting.era, painting.id.hashCode()) }.getOrNull() }
    DisposableEffect(sound) { onDispose { sound?.release() } }
    val musicVolume by career.musicVolumeFlow.collectAsState()
    // Avant prepare() : la musique s'ouvre directement au bon volume.
    LaunchedEffect(sound, musicVolume) { sound?.musicVolume(musicVolume) }
    LaunchedEffect(sound) { sound?.prepare() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { inFront = true }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { inFront = false }
    // Le piano ne joue que dans l'atelier, à l'écran, et jamais quand le son est coupé.
    LaunchedEffect(soundOn, musicOn, inFront) { sound?.music(soundOn && musicOn && inFront) }

    // Une note de bois à chaque touche, si le son n'est pas coupé.
    LaunchedEffect(state.lastStroke) {
        val stroke = state.lastStroke ?: return@LaunchedEffect
        if (soundOn) sound?.stroke(stroke.faithful, stroke.combo)
    }
    LaunchedEffect(state.showCompletion) {
        if (state.showCompletion && soundOn) sound?.fanfare()
    }

    // Une vibration franche et un petit arpège quand une couleur est terminée : la palette passe à la suivante.
    LaunchedEffect(state.colorsFinished) {
        if (state.colorsFinished > 0) {
            if (soundOn && !state.showCompletion) sound?.colourDone()
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.LONG_PRESS,
            )
        }
    }

    fun share() {
        scope.launch {
            runCatching {
                val uri = state.shareableImage()
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (!painting.isImported) {
                        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_text, painting.title, painting.artist))
                    }
                    clipData = ClipData.newRawUri(null, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, context.getString(R.string.share_canvas)))
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                Toast.makeText(context, R.string.share_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(5_000)
        showHint = false
    }

    // La bulle du petit œil, les premières fois : après le bandeau d'aide, puis elle s'efface.
    var eyeTip by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (career.peekTipsLeft <= 0 || tour != null) return@LaunchedEffect
        delay(if (showHint) 5_600 else 1_200)
        career.peekTipsLeft--
        eyeTip = true
        delay(8_000)
        eyeTip = false
    }
    LaunchedEffect(peek) {
        if (peek) {
            eyeTip = false
            career.peekTipsLeft = 0
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Tout l'atelier est posé sur le mur : barre du haut, toile et palette.
        Column(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .atelierWall(look)
                // Encoche et barres système comprises : rien ne passe dessous, même en paysage.
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
            ) {
                WallButton(look, onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back_to_gallery))
                }
                state.version
                val faithful = state.session.faithfulCount
                val total = state.canvas.regionCount
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        painting.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = Fraunces,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                        color = look.ink,
                    )
                    Text(
                        stringResource(
                            R.string.studio_progress,
                            stringResource(state.loaded.difficulty.labelRes),
                            faithful,
                            total,
                            faithful * 100 / maxOf(1, total),
                        ).uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                        color = look.meta,
                    )
                    val shown by animateFloatAsState(faithful.toFloat() / maxOf(1, total), label = "progress")
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(look.progressTrack),
                    ) {
                        Box(Modifier.fillMaxWidth(shown).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(look.progress))
                    }
                }
                Box {
                    WallButton(look, onClick = { menu = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more_options))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.overview)) },
                            leadingIcon = { Icon(Icons.Outlined.FitScreen, contentDescription = null) },
                            onClick = {
                                menu = false
                                scope.launch { state.camera.animateToOverview() }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.matter_menu, stringResource(state.matter.labelRes).lowercase())) },
                            leadingIcon = { Icon(Icons.Outlined.Brush, contentDescription = null) },
                            onClick = {
                                menu = false
                                chooseMatter = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_canvas)) },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                menu = false
                                share()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.settings)) },
                            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                            onClick = {
                                menu = false
                                settings = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.restart_canvas)) },
                            leadingIcon = { Icon(Icons.Outlined.RestartAlt, contentDescription = null) },
                            onClick = {
                                menu = false
                                confirmRestart = true
                            },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                PaintCanvas(state, peekOriginal = peek, look = look, modifier = Modifier.fillMaxSize().testTag(TAG_TOILE))

                HintBanner(visible = showHint, look = look, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
                EyeTip(visible = eyeTip, look = look, onDismiss = { eyeTip = false }, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 64.dp))
                ToastPill(state.toast, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
                if (tour != null) {
                    GuidedTourEffects(tour, state, peek) {
                        career.guidedDone = true
                        career.tourRequested = false
                    }
                    GuidedCard(
                        tour,
                        onNext = { tour.advance(state.camera.zoom) },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 72.dp),
                    )
                }

                // Outils flottants : annuler / rétablir à gauche, « trouver » à droite.
                Row(
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.version
                    FloatingTool(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), look, enabled = state.session.canUndo) { state.undo() }
                    FloatingTool(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), look, enabled = state.session.canRedo) { state.redo() }
                }
                // À droite, à portée de pouce : l'original (maintenir) et « trouver », écrits en toutes lettres.
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val peekHold = stringResource(R.string.peek_hold)
                    val peekOn = stringResource(R.string.peek_on)
                    val peekOff = stringResource(R.string.peek_off)
                    val peekShow = stringResource(R.string.peek_show)
                    val peekHide = stringResource(R.string.peek_hide)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .eyePulse(eyeTip || (guiding && tour?.step == 3))
                            .height(48.dp)
                            .wallButtonShadow(look, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (peek) MaterialTheme.colorScheme.secondaryContainer else look.button)
                            .border(1.5.dp, look.buttonEdge, RoundedCornerShape(24.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(onPress = {
                                    peek = true
                                    tryAwaitRelease()
                                    peek = false
                                })
                            }
                            // Avec TalkBack, maintenir n'a pas de sens : l'action bascule l'original.
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = peekHold
                                stateDescription = if (peek) peekOn else peekOff
                                onClick(label = if (peek) peekHide else peekShow) {
                                    peek = !peek
                                    true
                                }
                            }
                            .padding(horizontal = 14.dp),
                    ) {
                        val ink = if (peek) MaterialTheme.colorScheme.onSecondaryContainer else look.ink
                        Icon(Icons.Outlined.Visibility, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.peek_label), color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    state.version
                    val mistakes = state.session.mistakeCount
                    PillTool(
                        Icons.Outlined.CenterFocusStrong,
                        stringResource(R.string.find_label),
                        if (mistakes > 0) pluralStringResource(R.plurals.find_mistake, mistakes, mistakes) else stringResource(R.string.find_area),
                        look,
                        badge = mistakes,
                        modifier = Modifier.testTag(TAG_TROUVER),
                    ) { scope.launch { state.findNextRegion() } }
                }
            }
            PaletteBar(
                state,
                look,
                Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp).guideOutline(guiding && tour?.step == 0),
                lead = { MatterTile(state.matter, matterColour(state), open = chooseMatter) { chooseMatter = !chooseMatter } },
            )
        }

        if (state.pickerOpen) ColorPickerSheet(state)

        if (settings) SettingsSheet(career, onDismiss = { settings = false })

        if (chooseMatter) {
            MatterChooser(
                current = state.matter,
                color = matterColour(state),
                onChoose = { state.changeMatter(it) },
                onDismiss = { chooseMatter = false },
            )
        }

        if (confirmRestart) {
            AlertDialog(
                onDismissRequest = { confirmRestart = false },
                icon = { Icon(Icons.Outlined.RestartAlt, contentDescription = null) },
                title = { Text(stringResource(R.string.restart_title)) },
                text = { Text(stringResource(R.string.restart_text)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmRestart = false
                        state.restart()
                    }) { Text(stringResource(R.string.restart)) }
                },
                dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text(stringResource(R.string.keep)) } },
            )
        }

        if (state.showCompletion) {
            WinScreen(
                state = state,
                career = career,
                onShare = { share() },
                onOneMore = {
                    state.showCompletion = false
                    if (career.shouldAskReview(state.allPaintings)) askForReview(context)
                    onBack()
                },
                onAdmire = {
                    state.showCompletion = false
                    scope.launch { state.camera.animateToOverview() }
                },
                onVarnish = { if (soundOn) sound?.varnish() },
                onShareFilm = { film ->
                    runCatching {
                        val uri = FilmVideo.make(context, film, painting.title)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            if (!painting.isImported) {
                                putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_text, painting.title, painting.artist))
                            }
                            clipData = ClipData.newRawUri(null, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, context.getString(R.string.film_share)))
                    }.onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Toast.makeText(context, R.string.film_failed, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            BackHandler { state.showCompletion = false }
        }
    }
}

/** La couleur des échantillons de matière : celle qu'on tient au pinceau, sinon la première du tableau. */
private fun matterColour(state: StudioState): Color {
    val argb = when (val tool = state.tool) {
        is Tool.Palette -> state.canvas.palette[tool.index]
        is Tool.Custom -> tool.color
        else -> state.canvas.palette.firstOrNull() ?: 0x2B5BA8
    }
    return Color(argb or (0xFF shl 24))
}

/** Petit mot de jeu (série, couleur finie, nouveau rang) qui s'affiche un instant puis s'en va. */
@Composable
private fun ToastPill(toast: GameToast?, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf<GameToast?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(toast) {
        if (toast == null) return@LaunchedEffect
        shown = toast
        visible = true
        delay(if (toast is GameToast.RankUp) 2_600 else 1_600)
        visible = false
    }
    val names = rankNames()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut(),
        modifier = modifier,
    ) {
        // Le dernier mot reste affiché pendant qu'il s'efface.
        shown?.let { t -> ToastContent(t, names) }
    }
}

@Composable
private fun ToastContent(t: GameToast, names: Array<String>) {
    val rankUp = t is GameToast.RankUp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (rankUp) Play.Sun else Play.Ink.copy(alpha = 0.86f))
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (t is GameToast.ColourDone) {
            ColourDot(Color(t.color or (0xFF shl 24)))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            when (t) {
                is GameToast.Combo -> stringResource(R.string.combo, t.count)
                is GameToast.ColourDone -> stringResource(R.string.colour_done, t.number)
                is GameToast.RankUp -> stringResource(R.string.rank_up, names[t.rank])
            },
            color = if (rankUp) Play.Ink else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}

/** Bandeau d'aide affiché à l'ouverture d'une toile vierge. */
@Composable
private fun HintBanner(visible: Boolean, look: AtelierLook, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier,
    ) {
        Text(
            stringResource(R.string.hint),
            style = MaterialTheme.typography.labelLarge,
            color = look.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .wallButtonShadow(look)
                .clip(RoundedCornerShape(50))
                .background(if (look.evening) Color(0xE61E140E) else Color(0xEBFFFCF5))
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 320.dp),
        )
    }
}

/**
 * Bulle accrochée sous le petit œil : elle explique qu'on le maintient pour voir le vrai tableau.
 * Sa pointe vise le bouton (deuxième en partant de la droite de la barre du haut).
 */
@Composable
private fun EyeTip(visible: Boolean, look: AtelierLook, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val paper = if (look.evening) Color(0xF21E140E) else Color(0xF7FFFCF5)
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 280.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(paper)
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } }
                    .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, tint = Play.Coral, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.peek_tip), style = MaterialTheme.typography.bodyMedium, color = look.ink)
            }
            // La pointe, au-dessus du bouton « Original » (marge de 12 dp, « Trouver » d'environ 110 dp).
            androidx.compose.foundation.Canvas(Modifier.padding(end = 150.dp).size(16.dp, 9.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close()
                }
                drawPath(path, paper)
            }
        }
    }
}

/** Un anneau corail qui bat doucement autour du petit œil tant que sa bulle est affichée. */
@Composable
private fun Modifier.eyePulse(active: Boolean): Modifier {
    if (!active) return this
    val beat = androidx.compose.animation.core.rememberInfiniteTransition(label = "eye")
    val k by beat.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1_300)),
        label = "eyePulse",
    )
    return drawBehind {
        drawCircle(Play.Coral, radius = size.minDimension / 2f * (0.85f + 0.35f * k), alpha = 0.55f * (1f - k))
    }
}

/** Ombre légère des boutons posés sur le mur, le jour seulement : le soir, la lampe n'en fait pas. */
private fun Modifier.wallButtonShadow(look: AtelierLook, shape: androidx.compose.ui.graphics.Shape = CircleShape) =
    if (look.buttonShadow) shadow(2.dp, shape, ambientColor = Color(0xFF3C1E0A), spotColor = Color(0xFF3C1E0A)) else this

/** Bouton en gélule, icône et mot : « Trouver ». La pastille corail compte les zones à reprendre. */
@Composable
private fun PillTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String,
    look: AtelierLook,
    modifier: Modifier = Modifier,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    Box(modifier) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(24.dp),
            color = look.button,
            contentColor = look.ink,
            border = BorderStroke(1.5.dp, look.buttonEdge),
            modifier = Modifier
                .height(48.dp)
                .wallButtonShadow(look, RoundedCornerShape(24.dp))
                .semantics(mergeDescendants = true) { contentDescription = description },
        ) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.clearAndSetSemantics {})
            }
        }
        if (badge > 0) {
            Text(
                if (badge > 99) "99+" else badge.toString(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .clearAndSetSemantics {}
                    .widthIn(min = 20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Play.Coral)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

/** Bouton rond bordé, crème le jour, brun sombre le soir : lisible sur le mur comme sur la toile. */
@Composable
private fun WallButton(look: AtelierLook, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = look.button,
        contentColor = look.ink,
        border = BorderStroke(1.5.dp, look.buttonEdge),
        modifier = Modifier.size(48.dp).padding(2.dp).wallButtonShadow(look),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun FloatingTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    look: AtelierLook,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.38f, label = "alpha")
    Box(modifier) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = look.button,
            contentColor = look.ink.copy(alpha = alpha),
            border = BorderStroke(1.5.dp, look.buttonEdge),
            modifier = Modifier.size(48.dp).wallButtonShadow(look),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = description) }
        }
        // Le nombre de zones à reprendre, en pastille corail sur le bouton.
        if (badge > 0) {
            Text(
                if (badge > 99) "99+" else badge.toString(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .clearAndSetSemantics {}
                    .widthIn(min = 20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Play.Coral)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun LoadingScreen(painting: Painting, difficulty: Difficulty, progress: Float?, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(painting.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
            Text(painting.artist, style = CartelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.width(220.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.preparing, stringResource(difficulty.labelRes).lowercase()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(stringResource(R.string.open_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_gallery)) }
            }
        }
    }
}
