package cl.lossless.player.lyrics

/**
 * Lógica común de "Sincronizar a mano" (Android y escritorio): qué se guarda y cuándo la
 * canción terminó, para guardar solo lo marcado aunque no dé tiempo de pulsar Guardar.
 */
object TapSync {
    /** Margen (ms) para considerar que la reproducción estaba en el final de la pista. */
    const val NEAR_END_MS = 2_500L

    /**
     * Líneas con tiempo listas para guardar, o null si aún faltan líneas por marcar: una
     * sincronización a medias no reemplaza la letra que ya había.
     */
    fun result(lines: List<String>, marks: List<Long>): List<LyricLine>? =
        if (lines.isNotEmpty() && marks.size >= lines.size) lines.mapIndexed { i, text -> LyricLine(marks[i], text) } else null
}

/**
 * Detecta, a partir de las lecturas de posición, que la pista que se está sincronizando llegó a
 * su fin sin cambiar de pista: la cola se detuvo al final o la pista volvió a empezar (repetir
 * una). El cambio a otra pista lo detecta cada interfaz al cerrarse el editor.
 */
class TrackEndWatcher(private val nearEndMs: Long = TapSync.NEAR_END_MS) {
    private var lastPositionMs = 0L
    private var lastDurationMs = 0L

    /** Devuelve true una vez por cada vez que la pista termina. */
    fun onProgress(positionMs: Long, durationMs: Long, playing: Boolean): Boolean {
        val wasNearEnd = lastDurationMs > 0 && lastPositionMs >= lastDurationMs - nearEndMs
        lastPositionMs = positionMs
        lastDurationMs = durationMs
        if (durationMs <= 0) return false
        // Se detuvo en el final (Android deja la posición en la duración al acabar la cola).
        val stoppedAtEnd = !playing && positionMs >= durationMs - 500
        // Estaba en el final y ahora está al principio: volvió a empezar o se descargó la pista.
        val wrapped = wasNearEnd && positionMs < nearEndMs
        if (stoppedAtEnd || wrapped) {
            // Evita volver a avisar mientras sigue detenida en el final.
            lastPositionMs = 0L
            lastDurationMs = 0L
            return true
        }
        return false
    }
}
