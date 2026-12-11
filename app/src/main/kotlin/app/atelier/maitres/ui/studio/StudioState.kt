package app.atelier.maitres.ui.studio

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.atelier.maitres.core.PaintingSession
import app.atelier.maitres.data.CanvasPreview
import app.atelier.maitres.data.Career
import app.atelier.maitres.data.Exhibition
import app.atelier.maitres.data.Exhibitions
import app.atelier.maitres.data.LoadedCanvas
import app.atelier.maitres.data.Painting
import app.atelier.maitres.data.PaintingRepository
import app.atelier.maitres.data.canvasBonus
import app.atelier.maitres.data.colourBonus
import app.atelier.maitres.data.zonePoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** L'outil tenu en main. */
sealed interface Tool {
    /** Une couleur de la palette du maître (zones numérotées). */
    data class Palette(val index: Int) : Tool

    /** Une couleur libre choisie au nuancier. */
    data class Custom(val color: Int) : Tool

    data object Eraser : Tool
}

/** Petit mot de jeu affiché un instant au-dessus de la toile. */
sealed interface GameToast {
    val id: Long

    data class Combo(val count: Int, override val id: Long = System.nanoTime()) : GameToast

    data class ColourDone(val number: Int, val color: Int, override val id: Long = System.nanoTime()) : GameToast

    data class RankUp(val rank: Int, override val id: Long = System.nanoTime()) : GameToast
}

/**
 * État de l'atelier pour une toile ouverte : session de peinture, rendu, outil courant,
 * sauvegarde automatique. Toutes les méthodes s'appellent depuis le thread principal.
 */
@Stable
class StudioState(
    val loaded: LoadedCanvas,
    val repository: PaintingRepository,
    private val career: Career,
    /** Toile du jour : chaque touche gagnée compte double. */
    val daily: Boolean,
    private val scope: CoroutineScope,
) {
    val canvas = loaded.canvas
    val session = PaintingSession(canvas, loaded.savedFills)
    val renderer = CanvasRenderer(canvas, session, loaded.original, loaded.relief, career.matter.percent)

    /** L'épaisseur de la peinture, choisie dans le menu de l'atelier. */
    var matter by mutableStateOf(career.matter)
        private set

    fun changeMatter(value: app.atelier.maitres.data.Matter) {
        matter = value
        career.matter = value
        renderer.reliefPercent = value.percent
        version++
    }
    val camera = CanvasCamera(canvas.width, canvas.height)

    /** Incrémenté à chaque modification visible : le dessin le lit pour se rafraîchir. */
    var version by mutableIntStateOf(0)
        private set

    var tool by mutableStateOf<Tool>(Tool.Palette(nextUnfinishedColor(after = canvas.palette.size - 1) ?: 0))
        private set

    /** Couleurs libres utilisées pendant la séance, proposées à côté de la palette. */
    val customColors = mutableStateListOf<Int>()

    /** Zone dont l'utilisateur veut choisir la couleur (appui long), ou null. */
    var pickerRegion by mutableStateOf<Int?>(null)
        private set
    var pickerOpen by mutableStateOf(false)
        private set

    /** Dernière touche de pinceau, pour l'animation d'éclaboussure. */
    var lastStroke by mutableStateOf<Stroke?>(null)
        private set

    var showCompletion by mutableStateOf(false)

    /** La fin n'est célébrée qu'une fois par séance, même si l'on annule puis rétablit. */
    private var celebrated = session.isComplete

    /** Incrémenté quand toutes les zones d'une couleur sont peintes, pour un retour haptique. */
    var colorsFinished by mutableIntStateOf(0)
        private set

    // ---------------------------------------------------------------- jeu

    private val painting = loaded.painting
    private val difficulty = loaded.difficulty
    private val mult = if (daily) 2 else 1

    /**
     * L'ordre dans lequel chaque zone a été réussie (1, 2, 3… ; 0 tant qu'elle ne l'est pas,
     * ou pour une toile commencée avant le film) : le film de fin la rejoue dans cet ordre.
     */
    val paintOrder: IntArray = repository.readOrder(loaded.painting, loaded.difficulty, canvas.regionCount).also { order ->
        // Une zone juste sans rang (toile commencée avant la mise à jour) passe en tête du film.
        for (r in order.indices) if (!session.isFaithful(r)) order[r] = 0
    }
    private var paintStep = paintOrder.maxOrNull() ?: 0

    /** Seules les zones au-delà du meilleur score déjà atteint rapportent des touches. */
    private var highWater = maxOf(career.highWater(painting, difficulty), session.faithfulCount)
    private val coloursDone = career.coloursDone(painting, difficulty).toMutableSet()
    private var streakOfGood = 0

    /** Un nouveau rang prime sur les autres petits mots de la même touche. */
    private var rankedNow = false

    /** Touches gagnées pendant la séance. */
    var earned by mutableIntStateOf(0)
        private set

    /** Rangs atteints pendant la séance, dans l'ordre. */
    val rankUps = mutableStateListOf<Int>()

    /** Vrai si la toile vient d'être finie à ce niveau pour la première fois. */
    var firstWin by mutableStateOf(false)
        private set

    /** L'exposition du mois, si cette toile vient de la compléter. */
    var exhibitionWon by mutableStateOf<Exhibition?>(null)
        private set

    var toast by mutableStateOf<GameToast?>(null)
        private set

    /** Toutes les toiles de la galerie (catalogue et imports). */
    val allPaintings: List<Painting> get() = repository.paintings.value

    /** Toiles déballées grâce aux rangs gagnés pendant la séance. */
    fun unlockedPaintings(): List<Painting> =
        repository.paintings.value.filter { it.unlockRank > 0 && it.unlockRank in rankUps }

    private fun gain(points: Int) {
        if (points <= 0) return
        earned += points
        val rank = career.earn(points)
        if (rank >= 0) {
            rankUps += rank
            rankedNow = true
            toast = GameToast.RankUp(rank)
        }
    }

    private var saveJob: Job? = null
    private var dirty = false

    /** Une touche de pinceau : où, quelle couleur, si elle est juste et la série de coups justes en cours. */
    data class Stroke(val imagePoint: Offset, val color: Int, val faithful: Boolean, val combo: Int, val id: Long)

    init {
        renderer.setHighlight((tool as? Tool.Palette)?.index ?: -1)
        career.setHighWater(painting, difficulty, highWater)
    }

    // ---------------------------------------------------------------- gestes

    fun onTap(imagePoint: Offset) {
        val region = canvas.regionAt(imagePoint.x.toInt(), imagePoint.y.toInt())
        if (region < 0) return
        when (val t = tool) {
            is Tool.Palette -> paint(region, canvas.palette[t.index], imagePoint)
            is Tool.Custom -> paint(region, t.color, imagePoint)
            Tool.Eraser -> commit(session.erase(region))
        }
    }

    fun onLongPress(imagePoint: Offset) {
        val region = canvas.regionAt(imagePoint.x.toInt(), imagePoint.y.toInt())
        if (region < 0) return
        pickerRegion = region
        pickerOpen = true
    }

    fun openPicker() {
        pickerRegion = null
        pickerOpen = true
    }

    fun closePicker() {
        pickerOpen = false
        pickerRegion = null
    }

    /** Couleur choisie au nuancier : devient l'outil courant, et peint la zone visée s'il y en a une. */
    fun onPicked(color: Int) {
        val region = pickerRegion
        val paletteIndex = canvas.palette.indexOf(color)
        if (paletteIndex >= 0) select(Tool.Palette(paletteIndex)) else {
            if (color !in customColors) customColors.add(0, color)
            select(Tool.Custom(color))
        }
        if (region != null) {
            val point = Offset(canvas.labelX[region], canvas.labelY[region])
            paint(region, color, point)
        }
        closePicker()
    }

    fun select(newTool: Tool) {
        tool = newTool
        renderer.setHighlight((newTool as? Tool.Palette)?.index ?: -1)
        version++
    }

    // ---------------------------------------------------------------- édition

    fun undo() = commit(session.undo())

    fun redo() = commit(session.redo())

    /** Efface toute la toile, en une action que l'on peut annuler. */
    fun restart() = commit(session.paintAll(IntArray(canvas.regionCount) { it }, PaintingSession.EMPTY))

    private fun paint(region: Int, color: Int, point: Offset) {
        val before = session.fills[region]
        val changed = session.paint(region, color)
        if (changed.isEmpty()) return
        rankedNow = false
        commit(changed)
        if (color != PaintingSession.EMPTY) renderer.spread(region, point.x, point.y, before, System.nanoTime())
        score(region)
        lastStroke = Stroke(point, color, session.isFaithful(region), streakOfGood, System.nanoTime())
        advanceIfColorDone(region)
        if (session.isComplete && !celebrated) {
            celebrated = true
            firstWin = career.markWon(painting, difficulty)
            if (firstWin) gain(difficulty.canvasBonus * mult)
            exhibitionWon = career.recordFinish(painting)
            if (exhibitionWon != null) gain(Exhibitions.BONUS)
            showCompletion = true
        }
    }

    /** Touches pour les zones jamais encore réussies, et une série tous les dix coups justes. */
    private fun score(region: Int) {
        if (!session.isFaithful(region)) {
            streakOfGood = 0
            return
        }
        streakOfGood++
        val faithful = session.faithfulCount
        if (faithful > highWater) {
            gain((faithful - highWater) * difficulty.zonePoints * mult)
            highWater = faithful
            career.setHighWater(painting, difficulty, highWater)
        }
        if (streakOfGood % COMBO == 0 && !rankedNow) toast = GameToast.Combo(streakOfGood)
    }

    /** Fait avancer les couleurs qui s'étalent, à chaque image ; vrai s'il en reste. */
    fun animate(now: Long): Boolean {
        val going = renderer.tick(now)
        version++
        return going
    }

    private fun commit(changed: IntArray) {
        if (changed.isEmpty()) return
        for (r in changed) {
            if (!session.isFaithful(r)) paintOrder[r] = 0
            else if (paintOrder[r] == 0) paintOrder[r] = ++paintStep
        }
        renderer.refresh(changed)
        version++
        dirty = true
        scheduleSave()
    }

    /** Quand une couleur est terminée, on passe d'elle-même à la suivante. */
    private fun advanceIfColorDone(painted: Int) {
        val current = (tool as? Tool.Palette)?.index ?: return
        if (session.remainingPerColor[current] > 0) return
        // Seule la touche qui achève la couleur compte, pas celles posées ensuite avec elle.
        if (canvas.regionColor[painted] == current && session.isFaithful(painted)) {
            colorsFinished++
            if (coloursDone.add(current)) {
                career.setColoursDone(painting, difficulty, coloursDone)
                gain(difficulty.colourBonus * mult)
            }
            if (!rankedNow) toast = GameToast.ColourDone(current + 1, canvas.palette[current])
        }
        nextUnfinishedColor(after = current)?.let { select(Tool.Palette(it)) }
    }

    /** Première couleur inachevée après [after], en faisant le tour de la palette. */
    private fun nextUnfinishedColor(after: Int): Int? {
        val n = canvas.palette.size
        return (1..n).map { (after + it) % n }.firstOrNull { session.remainingPerColor[it] > 0 }
    }

    // ---------------------------------------------------------------- aide

    /** Centre la caméra sur la plus grande zone restante de la couleur courante. */
    suspend fun findNextRegion() {
        // Les erreurs d'abord : une zone peinte de travers se perd vite dans la toile.
        val mistake = session.mistakes().maxByOrNull { canvas.labelRadius[it] }
        if (mistake != null) {
            select(Tool.Palette(canvas.regionColor[mistake]))
            focus(mistake)
            return
        }
        val index = (tool as? Tool.Palette)?.index ?: nextUnfinishedColor(after = canvas.palette.size - 1) ?: return
        if (tool !is Tool.Palette) select(Tool.Palette(index))
        val target = session.unfinishedRegions(index).maxByOrNull { canvas.labelRadius[it] } ?: return
        focus(target)
    }

    /** Amène la zone au centre, à un zoom où son numéro est confortable à lire et à toucher. */
    private suspend fun focus(region: Int) {
        val zoom = (14f / canvas.labelRadius[region]).coerceIn(1.5f, 8f)
        camera.animateTo(Offset(canvas.labelX[region], canvas.labelY[region]), zoom)
    }

    // ---------------------------------------------------------------- partage

    /** Image de la toile prête à être partagée (le rendu est copié avant de quitter le thread principal). */
    suspend fun shareableImage(): Uri = repository.shareableImage(loaded.painting, renderer.exportBitmap())

    // ---------------------------------------------------------------- sauvegarde

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DELAY_MS)
            persist()
        }
    }

    /** Écrit immédiatement (sortie d'écran, mise en arrière-plan). */
    fun saveNow() {
        saveJob?.cancel()
        saveJob = null
        persist()
    }

    private fun persist() {
        if (!dirty) return
        dirty = false
        repository.saveProgress(
            loaded.painting,
            loaded.difficulty,
            session.fills.copyOf(),
            session.faithfulCount,
            CanvasPreview(renderer.cleanPixels(), renderer.width, renderer.height),
        )
        repository.saveOrder(loaded.painting, loaded.difficulty, paintOrder.copyOf())
    }

    private companion object {
        const val SAVE_DELAY_MS = 800L
        const val COMBO = 10
    }
}
