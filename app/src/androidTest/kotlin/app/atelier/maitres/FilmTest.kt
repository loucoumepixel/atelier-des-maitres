package app.atelier.maitres

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.atelier.maitres.core.Difficulty
import app.atelier.maitres.data.Painting
import app.atelier.maitres.ui.studio.FilmVideo
import app.atelier.maitres.ui.studio.PaintFilm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Le film de fin : il rejoue toute la toile, et la vidéo à partager se fabrique sur le téléphone. */
@RunWith(AndroidJUnit4::class)
class FilmTest {

    @Test
    fun leFilmRejoueLaToileEtDevientUneVideo() {
        val toile = Banc.toiles.first()
        // On repart d'une toile vierge : chaque zone doit être peinte dans ce test.
        effacer(toile)
        val film = Banc.ouvrir(toile, Difficulty.FACILE) { state ->
            Banc.surLeFilPrincipal {
                for (region in 0 until state.canvas.regionCount) Banc.peindreJuste(state, region)
                state.saveNow()
                assertTrue("la toile n'est pas terminée", state.session.isComplete)
                // Chaque zone réussie a son rang dans le film.
                assertTrue("des zones sans rang", state.paintOrder.all { it > 0 })
                PaintFilm.of(state)
            }
        }
        film.showUpTo(film.regionCount)
        assertEquals(film.regionCount, film.shown)
        film.showUpTo(0)
        assertEquals(0, film.shown)

        val dossier = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val video = File(dossier, "film-test.mp4")
        video.delete()
        FilmVideo.encode(film, video)
        assertTrue("vidéo vide : ${video.length()} octets", video.length() > 1_000)
        video.delete()
        // Les autres tests du parcours peignent cette toile : on la leur rend vierge.
        effacer(toile)
    }

    private fun effacer(toile: Painting) {
        val repository = Banc.app.repository
        // La sauvegarde de la toile finie peut arriver après coup : on attend qu'elle soit là avant d'effacer.
        Thread.sleep(1_000)
        if (repository.stats(toile).none { it.difficulty == Difficulty.FACILE }) return
        repository.resetProgress(toile, Difficulty.FACILE)
        val limite = System.currentTimeMillis() + 15_000
        while (repository.stats(toile).any { it.difficulty == Difficulty.FACILE } && System.currentTimeMillis() < limite) Thread.sleep(100)
    }
}
