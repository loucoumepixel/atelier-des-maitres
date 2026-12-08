package app.atelier.maitres

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.ui.home.AtelierShell
import app.atelier.maitres.ui.home.Tab
import app.atelier.maitres.ui.intro.StudioIntro
import app.atelier.maitres.ui.studio.AmbiencePlayer
import app.atelier.maitres.ui.studio.StudioScreen
import app.atelier.maitres.ui.theme.AtelierTheme
import app.atelier.maitres.ui.welcome.WelcomeScreen

/** La toile qui se peint toute seule, montrée au tout premier lancement. */
private const val WELCOME = "accueil"

/** La toile de la démonstration de l'accueil, qui devient la première toile guidée. */
private const val FIRST_PAINTING = "nuit_etoilee"

class MainActivity : ComponentActivity() {
    /** L'ambiance de salle sous la galerie et le musée. */
    private val ambience by lazy { AmbiencePlayer(applicationContext) }

    /** Vrai quand l'application est à l'écran : l'ambiance se tait en arrière-plan. */
    private var onScreen by mutableStateOf(false)

    override fun onStart() {
        super.onStart()
        onScreen = true
    }

    override fun onStop() {
        onScreen = false
        super.onStop()
    }

    override fun onDestroy() {
        ambience.release()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as AtelierApp).repository
        val career = (application as AtelierApp).career

        setContent {
            AtelierTheme {
                // Navigation volontairement simple : deux états sauvegardables. [tab] est l'onglet
                // affiché ; [open] vaut WELCOME au tout premier lancement, "id|NIVEAU" quand une
                // toile est ouverte, null sinon.
                var open by rememberSaveable {
                    mutableStateOf<String?>(if (career.touches == 0 && !career.guidedDone) WELCOME else null)
                }
                var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
                // L'intro du studio, une fois par lancement (pas à chaque rotation de l'écran).
                var introShown by rememberSaveable { mutableStateOf(false) }
                var revealed by rememberSaveable { mutableStateOf(false) }
                val musicOn by career.musicFlow.collectAsState()
                val musicVolume by career.musicVolumeFlow.collectAsState()
                LaunchedEffect(musicVolume) { ambience.setVolume(musicVolume) }

                // Hors de l'atelier seulement : l'atelier a la musique de son époque.
                LaunchedEffect(open, revealed, onScreen, musicOn) {
                    ambience.play(revealed && onScreen && musicOn && open == null)
                }

                Box(Modifier.fillMaxSize()) {
                    if (revealed) AnimatedContent(
                        targetState = open,
                        transitionSpec = {
                            (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith fadeOut(tween(200))
                        },
                        label = "navigation",
                    ) { target ->
                        val parts = target?.split('|')
                        val painting = parts?.let { repository.painting(it[0]) }
                        val difficulty = parts?.getOrNull(1)?.let { name -> Difficulty.entries.firstOrNull { it.name == name } }
                        if (target == WELCOME) {
                            WelcomeScreen(
                                career = career,
                                onEnter = {
                                    // La première toile, guidée pas à pas : celle qui vient de se peindre sous ses yeux.
                                    val first = repository.painting(FIRST_PAINTING) ?: repository.paintings.value.firstOrNull()
                                    open = first?.let { "${it.id}|${Difficulty.FACILE.name}" }
                                },
                                onSkip = {
                                    tab = Tab.PAINTINGS
                                    open = null
                                },
                            )
                        } else if (painting != null && difficulty != null) {
                            StudioScreen(
                                painting = painting,
                                difficulty = difficulty,
                                repository = repository,
                                career = career,
                                onBack = { open = null },
                            )
                        } else {
                            AtelierShell(
                                repository = repository,
                                career = career,
                                tab = tab,
                                onTab = { tab = it },
                                onOpen = { p, d -> open = "${p.id}|${d.name}" },
                            )
                        }
                    }
                    if (!introShown) {
                        StudioIntro(sound = career.soundOn, onReveal = { revealed = true }, onDone = { introShown = true })
                    }
                }
            }
        }
    }
}
