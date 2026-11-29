package dev.lluissunol.extratimers.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El tema es desa com el `name` de l'enum ([ThemeMode.storageValue]): aquests tests fixen el
 * roundtrip i què passa quan a les preferències hi ha un valor vell, buit o desconegut.
 */
class ThemeModeTest {

  @Test
  fun capValorDesat_elTemaEsSistema() {
    assertEquals(ThemeMode.SISTEMA, ThemeMode.fromStorage(null))
    assertEquals(ThemeMode.SISTEMA, ThemeMode.DEFAULT)
  }

  @Test
  fun roundtrip_deCadaTema() {
    ThemeMode.entries.forEach { mode ->
      assertEquals(mode, ThemeMode.fromStorage(mode.storageValue))
    }
  }

  @Test
  fun valorDesconegut_oBuit_esElTemaPerDefecte() {
    assertEquals(ThemeMode.SISTEMA, ThemeMode.fromStorage(""))
    assertEquals(ThemeMode.SISTEMA, ThemeMode.fromStorage("clar"))
    assertEquals(ThemeMode.SISTEMA, ThemeMode.fromStorage("AUTOMATIC"))
  }

  @Test
  fun isDark_segonsElTemaIElSistema() {
    // Sistema: mana el sistema.
    assertTrue(ThemeMode.SISTEMA.isDark(systemInDarkTheme = true))
    assertFalse(ThemeMode.SISTEMA.isDark(systemInDarkTheme = false))
    // Forçats: manen ells, passi el que passi al sistema.
    assertFalse(ThemeMode.CLAR.isDark(systemInDarkTheme = true))
    assertFalse(ThemeMode.CLAR.isDark(systemInDarkTheme = false))
    assertTrue(ThemeMode.FOSC.isDark(systemInDarkTheme = true))
    assertTrue(ThemeMode.FOSC.isDark(systemInDarkTheme = false))
  }
}
