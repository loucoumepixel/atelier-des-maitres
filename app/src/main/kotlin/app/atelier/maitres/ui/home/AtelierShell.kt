package app.atelier.maitres.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Museum
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.maitres.R
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.data.Career
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.ui.gallery.DeleteImportDialog
import app.atelier.maitres.ui.gallery.GalleryScreen
import app.atelier.maitres.ui.gallery.PaintingChooser
import app.atelier.maitres.ui.journal.JournalScreen
import app.atelier.maitres.ui.museum.MuseumScreen
import app.atelier.maitres.ui.settings.SettingsSheet
import app.atelier.maitres.ui.theme.LocalPlayColors
import app.atelier.maitres.ui.theme.Play

/** Les quatre onglets du jeu, dans l'ordre de la barre du bas. */
enum class Tab { HOME, PAINTINGS, MUSEUM, JOURNAL }

/**
 * Le jeu hors de l'atelier : un onglet à l'écran et la barre d'onglets en bas. Le choix d'une
 * toile (niveau et matière) et les réglages s'ouvrent par-dessus, depuis n'importe quel onglet.
 */
@Composable
fun AtelierShell(
    repository: PaintingRepository,
    career: Career,
    tab: Tab,
    onTab: (Tab) -> Unit,
    onOpen: (Painting, Difficulty) -> Unit,
) {
    var choosing by remember { mutableStateOf<Painting?>(null) }
    var deleting by remember { mutableStateOf<Painting?>(null) }
    var settings by remember { mutableStateOf(false) }
    val colors = LocalPlayColors.current

    // Retour depuis un onglet : on revient à l'accueil avant de quitter le jeu.
    BackHandler(enabled = tab != Tab.HOME) { onTab(Tab.HOME) }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                // La barre du bas prend la marge des boutons du téléphone : les onglets n'en ont plus besoin.
                .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (fadeIn(tween(250)) + slideInHorizontally(tween(250)) { w -> if (forward) w / 12 else -w / 12 }) togetherWith fadeOut(tween(150))
                },
                label = "onglets",
            ) { target ->
                when (target) {
                    Tab.HOME -> HomeScreen(
                        repository = repository,
                        career = career,
                        onOpen = onOpen,
                        onChoose = { choosing = it },
                        onJournal = { onTab(Tab.JOURNAL) },
                        onSettings = { settings = true },
                    )
                    Tab.PAINTINGS -> GalleryScreen(
                        repository = repository,
                        career = career,
                        onChoose = { choosing = it },
                        onDelete = { deleting = it },
                        onSettings = { settings = true },
                    )
                    Tab.MUSEUM -> MuseumScreen(repository = repository, career = career, onBack = { onTab(Tab.HOME) })
                    Tab.JOURNAL -> JournalScreen(career = career, repository = repository, onBack = { onTab(Tab.HOME) })
                }
            }
        }
        TabBar(tab, onTab)
    }

    choosing?.let { painting ->
        PaintingChooser(
            painting = painting,
            repository = repository,
            career = career,
            onDismiss = { choosing = null },
            onOpen = onOpen,
        )
    }
    deleting?.let { painting -> DeleteImportDialog(painting, repository, onDismiss = { deleting = null }) }
    if (settings) SettingsSheet(career, onDismiss = { settings = false })
}

/** La barre d'onglets : papier crème, liseré d'encre, l'onglet actif dans une pastille jaune. */
@Composable
private fun TabBar(tab: Tab, onTab: (Tab) -> Unit) {
    val colors = LocalPlayColors.current
    val items = listOf(
        Triple(Tab.HOME, Icons.Outlined.Home, R.string.nav_home),
        Triple(Tab.PAINTINGS, Icons.Outlined.Collections, R.string.nav_paintings),
        Triple(Tab.MUSEUM, Icons.Outlined.Museum, R.string.nav_museum),
        Triple(Tab.JOURNAL, Icons.AutoMirrored.Outlined.MenuBook, R.string.nav_journal),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.polaroid)
            .drawBehind { drawLine(colors.ink, Offset(0f, 0f), Offset(size.width, 0f), 2.5.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .height(68.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (t, icon, label) ->
            TabItem(icon, stringResource(label), selected = t == tab, modifier = Modifier.weight(1f).testTag("onglet_${t.name}")) { onTab(t) }
        }
    }
}

@Composable
private fun TabItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    val k by animateFloatAsState(if (selected) 1f else 0f, tween(250), label = "onglet")
    Column(
        modifier
            .height(68.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(
            Modifier
                .width(60.dp)
                .height(32.dp)
                .drawBehind {
                    // La pastille jaune s'ouvre depuis le centre quand l'onglet devient actif.
                    if (k <= 0f) return@drawBehind
                    val w = size.width * (0.6f + 0.4f * k)
                    val h = size.height
                    val topLeft = Offset((size.width - w) / 2f, 0f)
                    val corner = androidx.compose.ui.geometry.CornerRadius(h / 2f)
                    drawRoundRect(Play.Sun.copy(alpha = k), topLeft, androidx.compose.ui.geometry.Size(w, h), corner)
                    drawRoundRect(
                        Play.Ink.copy(alpha = k), topLeft, androidx.compose.ui.geometry.Size(w, h), corner,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) Play.Ink else colors.kraft, modifier = Modifier.size(24.dp))
        }
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) colors.ink else colors.kraft,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
