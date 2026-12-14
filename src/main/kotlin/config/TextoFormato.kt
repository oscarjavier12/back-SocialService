package config

/**
 * Limpia los textos con formato (nombre, objetivo, impacto social).
 * Solo deja pasar <b>, <i>, <u> (y sus cierres). Todo lo demás se escapa:
 *   &  ->  &amp;      <  ->  &lt;      >  ->  &gt;
 * Así, aunque alguien llame a la API directamente (sin pasar por el formulario),
 * en la base de datos nunca habrá HTML peligroso.
 */
object TextoFormato {
    private val ETIQUETA = Regex("""</?[biu]>""", RegexOption.IGNORE_CASE)
    private val AMPERSAND_SUELTO = Regex("""&(?!(?:amp|lt|gt);)""")

    fun limpiar(texto: String?): String? {
        if (texto == null) return null

        val salida = StringBuilder()
        var ultimo = 0
        for (m in ETIQUETA.findAll(texto)) {
            salida.append(escapar(texto.substring(ultimo, m.range.first)))
            salida.append(m.value.lowercase())
            ultimo = m.range.last + 1
        }
        salida.append(escapar(texto.substring(ultimo)))
        return salida.toString().trim()
    }

    private fun escapar(t: String): String =
        t.replace(AMPERSAND_SUELTO, "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
}
