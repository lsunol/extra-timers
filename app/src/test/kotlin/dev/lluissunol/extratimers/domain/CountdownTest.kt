package dev.lluissunol.extratimers.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {
  @Test
  fun remaining_descomptaElTempsPassat() {
    val countdown = Countdown(endsAt = 10_000L)

    assertEquals(10_000L, countdown.remaining(0L))
    assertEquals(1L, countdown.remaining(9_999L))
  }

  @Test
  fun remaining_maiEsNegatiu() {
    val countdown = Countdown(endsAt = 10_000L)

    assertEquals(0L, countdown.remaining(10_000L))
    assertEquals(0L, countdown.remaining(99_000L))
  }

  @Test
  fun finished_quanArribaA_zero() {
    val countdown = Countdown(endsAt = 10_000L)

    assertFalse(countdown.finished(9_999L))
    assertTrue(countdown.finished(10_000L))
    assertTrue(countdown.finished(20_000L))
  }
}
