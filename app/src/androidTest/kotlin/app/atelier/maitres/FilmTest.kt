package app.atelier.maitres

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.atelier.maitres.core.Difficulty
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
        if (Banc.app.repository.stats(toile).any { it.difficulty == Difficulty.FACILE }) {
            Banc.app.repository.resetProgress(toile, Difficulty.FACILE)
            val limite = System.currentTimeMillis() + 15_000
            while (Banc.app.repository.stats(toile).any { it.difficulty == Difficulty.FACILE } && System.currentTimeMillis() < limite) Thread.sleep(100)
        }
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
    }
}
