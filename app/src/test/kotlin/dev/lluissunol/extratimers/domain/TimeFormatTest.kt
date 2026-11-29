package dev.lluissunol.extratimers.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
  @Test
  fun formatElapsed_arrodoneixCapAvall() {
    assertEquals("00:00", formatElapsed(0L))
    assertEquals("00:00", formatElapsed(999L))
    assertEquals("00:01", formatElapsed(1_000L))
    assertEquals("00:01", formatElapsed(1_999L))
    assertEquals("00:59", formatElapsed(59_999L))
    assertEquals("01:00", formatElapsed(60_000L))
    assertEquals("59:59", formatElapsed(3_599_999L))
  }

  @Test
  fun formatElapsed_ambHores() {
    assertEquals("1:00:00", formatElapsed(3_600_000L))
    assertEquals("1:01:01", formatElapsed(3_661_000L))
    assertEquals("10:00:00", formatElapsed(36_000_000L))
  }

  @Test
  fun formatElapsed_negatiu_esTractaComAZero() {
    assertEquals("00:00", formatElapsed(-5_000L))
  }

  @Test
  fun formatRemaining_arrodoneixCapAmunt() {
    assertEquals("00:00", formatRemaining(0L))
    assertEquals("00:01", formatRemaining(1L))
    assertEquals("00:01", formatRemaining(1_000L))
    assertEquals("00:02", formatRemaining(1_001L))
    assertEquals("01:00", formatRemaining(59_001L))
  }

  @Test
  fun formatRemaining_ambHores() {
    assertEquals("1:00:00", formatRemaining(3_600_000L))
    assertEquals("1:00:01", formatRemaining(3_600_001L))
  }

  @Test
  fun formatRemaining_maiEsNegatiu() {
    assertEquals("00:00", formatRemaining(-1_000L))
  }
}
