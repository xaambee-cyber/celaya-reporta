package mx.celayareporta.app.dominio

/**
 * ¿Se ve la foto? Revisión en el teléfono, sin internet, antes de mandarla:
 *  - brillo promedio (muy oscura),
 *  - varianza del laplaciano (muy borrosa o movida).
 * Trabaja sobre la luminancia de una versión chica (≈256 px) para ser instantánea.
 */
object CalidadFoto {
    enum class Problema { NINGUNO, OSCURA, BORROSA, SOBREEXPUESTA }

    data class Resultado(val problema: Problema, val brillo: Double, val nitidez: Double) {
        val ok: Boolean get() = problema == Problema.NINGUNO
        val mensaje: String
            get() = when (problema) {
                Problema.OSCURA -> "La foto salió muy oscura y no se distingue el problema."
                Problema.BORROSA -> "La foto salió movida o borrosa y no se distingue el problema."
                Problema.SOBREEXPUESTA -> "La foto salió demasiado clara (con mucho brillo)."
                Problema.NINGUNO -> "La foto se ve bien."
            }
    }

    const val MIN_BRILLO = 28.0
    const val MAX_BRILLO = 245.0
    const val MIN_NITIDEZ = 18.0

    /** `luma`: valores 0–255 en filas de `ancho`. */
    fun evaluar(luma: IntArray, ancho: Int, alto: Int): Resultado {
        require(luma.size == ancho * alto && ancho >= 3 && alto >= 3)
        var suma = 0L
        for (v in luma) suma += v
        val brillo = suma.toDouble() / luma.size

        var n = 0
        var media = 0.0
        var m2 = 0.0
        for (y in 1 until alto - 1) {
            for (x in 1 until ancho - 1) {
                val i = y * ancho + x
                val lap = (4 * luma[i] - luma[i - 1] - luma[i + 1] - luma[i - ancho] - luma[i + ancho]).toDouble()
                n++
                val d = lap - media
                media += d / n
                m2 += d * (lap - media)
            }
        }
        val nitidez = if (n > 1) m2 / (n - 1) else 0.0
        val problema = when {
            brillo < MIN_BRILLO -> Problema.OSCURA
            brillo > MAX_BRILLO -> Problema.SOBREEXPUESTA
            nitidez < MIN_NITIDEZ -> Problema.BORROSA
            else -> Problema.NINGUNO
        }
        return Resultado(problema, brillo, nitidez)
    }
}

/** Placas mexicanas típicas: "ABC-123-D", "GTO 1234", "123-ABC". Solo para difuminarlas. */
object Placas {
    private val patron = Regex("""^(?=.*\d)(?=.*[A-Z])[A-Z0-9]{2,4}[- ·.]?[A-Z0-9]{2,4}([- ·.]?[A-Z0-9]{1,2})?$""")

    fun pareceplaca(texto: String): Boolean {
        val t = texto.uppercase().trim().replace(Regex("\\s+"), " ")
        if (t.length !in 5..11) return false
        return patron.matches(t)
    }
}
