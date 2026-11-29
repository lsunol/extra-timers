package dev.lluissunol.extratimers.domain

/**
 * Tema triat per l'organitzador a la configuració.
 *
 * És Kotlin pur (el valor desat és [name]) perquè es pugui provar en JVM: decidir si la UI va fosca
 * a partir d'una preferència i de l'estat del sistema és lògica, no pintura.
 *
 * El valor per defecte és [SISTEMA]: la primera vegada l'app es comporta com qualsevol altra app.
 */
enum class ThemeMode {
  SISTEMA,
  CLAR,
  FOSC;

  /** Cert si cal pintar amb la paleta fosca, donat l'estat del tema del sistema. */
  fun isDark(systemInDarkTheme: Boolean): Boolean =
    when (this) {
      SISTEMA -> systemInDarkTheme
      CLAR -> false
      FOSC -> true
    }

  companion object {
    /** Valor per defecte quan encara no s'ha triat res. */
    val DEFAULT: ThemeMode = SISTEMA

    /** Tema desat (el [name]) o [DEFAULT] si és buit o desconegut (valor antic o corrupte). */
    fun fromStorage(value: String?): ThemeMode =
      entries.firstOrNull { it.name == value } ?: DEFAULT
  }

  /** Text que es desa a les preferències. */
  val storageValue: String
    get() = name
}
