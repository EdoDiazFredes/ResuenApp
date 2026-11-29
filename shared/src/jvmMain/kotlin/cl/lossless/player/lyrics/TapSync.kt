package cl.lossless.player.lyrics

/**
 * Lógica común de "Sincronizar a mano" (Android y escritorio): qué se guarda y cuándo la
 * canción terminó, para guardar solo el avance aunque no dé tiempo de pulsar Guardar.
 */
object TapSync {
    /** Margen (ms) para considerar que la reproducción estaba en el final de la pista. */
    const val NEAR_END_MS = 2_500L

    /** Separación para las líneas sin marcar cuando no se sabe cuánto dura la pista. */
    private const val FALLBACK_GAP_MS = 3_000L

    /**
     * Líneas con tiempo listas para guardar, o null si no se marcó ninguna. Si faltan líneas
     * por marcar (la canción terminó o se cambió de tema antes), se guarda igual el avance: las
     * marcadas con su tiempo exacto y las que faltan repartidas entre la última marca y el final
     * de la pista ([durationMs]), para que la letra quede completa y se pueda repasar después.
     */
    fun result(lines: List<String>, marks: List<Long>, durationMs: Long = 0): List<LyricLine>? {
        if (lines.isEmpty() || marks.isEmpty()) return null
        val marked = marks.take(lines.size)
        val missing = lines.size - marked.size
        if (missing == 0) return lines.mapIndexed { i, text -> LyricLine(marked[i], text) }
        val last = marked.last()
        val end = durationMs.takeIf { it > last + missing * 500L } ?: (last + (missing + 1) * FALLBACK_GAP_MS)
        val step = (end - last) / (missing + 1)
        return lines.mapIndexed { i, text ->
            LyricLine(if (i < marked.size) marked[i] else last + step * (i - marked.size + 1), text)
        }
    }
}

/**
 * Detecta, a partir de las lecturas de posición, que la pista que se está sincronizando llegó a
 * su fin sin cambiar de pista: la cola se detuvo al final o la pista volvió a empezar (repetir
 * una). El cambio a otra pista lo detecta cada interfaz al cerrarse el editor.
 */
class TrackEndWatcher(private val nearEndMs: Long = TapSync.NEAR_END_MS) {
    private var lastPositionMs = 0L
    private var lastDurationMs = 0L
    /** Ya se avisó que quedó detenida en el final; no se repite hasta que vuelva a sonar. */
    private var stoppedReported = false

    /** Devuelve true una vez por cada vez que la pista termina. */
    fun onProgress(positionMs: Long, durationMs: Long, playing: Boolean): Boolean {
        val wasNearEnd = lastDurationMs > 0 && lastPositionMs >= lastDurationMs - nearEndMs
        lastPositionMs = positionMs
        lastDurationMs = durationMs
        if (durationMs <= 0) return false
        // Se detuvo en el final (Android deja la posición en la duración al acabar la cola).
        val stoppedAtEnd = !playing && positionMs >= durationMs - 500
        if (!stoppedAtEnd) stoppedReported = false
        // Estaba en el final y ahora está al principio: volvió a empezar o se descargó la pista.
        val wrapped = wasNearEnd && positionMs < nearEndMs
        if ((stoppedAtEnd && !stoppedReported) || wrapped) {
            stoppedReported = stoppedAtEnd
            // Evita contar el mismo final como "volvió a empezar" en la lectura siguiente.
            lastPositionMs = 0L
            lastDurationMs = 0L
            return true
        }
        return false
    }
}
