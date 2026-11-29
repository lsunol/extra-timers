package dev.lluissunol.extratimers.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import dev.lluissunol.extratimers.domain.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * El tema forçat ha de canviar la paleta de veritat, no només un booleà: es llegeix
 * `MaterialTheme.colorScheme.surface` dins de l'arbre i es comprova la seva lluminositat.
 *
 * Es prova amb l'estat del sistema contrari al tema triat («Clar» amb el sistema en fosc i «Fosc»
 * amb el sistema en clar), que és el cas que trencaria si el tema s'ignorés.
 */
class ForcedThemeTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun ambFoscForcat_iElSistemaEnClar_elFonsEsFosc() {
    assertSurface(darkTheme = ThemeMode.FOSC.isDark(systemInDarkTheme = false)) { isDark ->
      assertTrue("El fons hauria de ser fosc, i no ho és", isDark)
    }
  }

  @Test
  fun ambClarForcat_iElSistemaEnFosc_elFonsEsClar() {
    assertSurface(darkTheme = ThemeMode.CLAR.isDark(systemInDarkTheme = true)) { isDark ->
      assertTrue("El fons hauria de ser clar, i no ho és", !isDark)
    }
  }

  /** Pinta el tema real amb [darkTheme] i passa la lectura de la superfície a [assert]. */
  private fun assertSurface(darkTheme: Boolean, assert: (isDark: Boolean) -> Unit) {
    val surface = arrayOf(Color.Unspecified)
    composeTestRule.setContent { CapturaSurface(darkTheme = darkTheme, surface = surface) }
    composeTestRule.runOnIdle {
      // Llindar ample a propòsit: només distingeix clar/fosc, no fixa un color concret.
      assert(surface[0].luminance() < 0.5f)
    }
  }

  @Composable
  private fun CapturaSurface(darkTheme: Boolean, surface: Array<Color>) {
    ExtraTimersTheme(darkTheme = darkTheme) {
      surface[0] = MaterialTheme.colorScheme.surface
      // Un fill real perquè la composició apliqui el tema sencer.
      Box(Modifier.size(8.dp)) { Text(text = "") }
    }
  }
}
