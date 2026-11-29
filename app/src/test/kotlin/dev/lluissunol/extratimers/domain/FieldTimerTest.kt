package dev.lluissunol.extratimers.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldTimerTest {
  private val clock = FakeClock()

  @Test
  fun nouCronometre_estaAturat_iAZero() {
    val timer = FieldTimer()

    assertFalse(timer.isRunning)
    assertNull(timer.runningSince)
    assertEquals(0L, timer.elapsed(clock.now()))
  }

  @Test
  fun start_desaLaMarca_iElapsedComencaAComptar() {
    clock.setTo(1_000L)
    val running = FieldTimer().start(clock.now())

    assertTrue(running.isRunning)
    assertEquals(1_000L, running.runningSince)
    assertEquals(0L, running.elapsed(clock.now()))

    clock.advanceBy(2_500L)
    assertEquals(2_500L, running.elapsed(clock.now()))
  }

  @Test
  fun start_esIdempotent_iNoReiniciaElComptador() {
    clock.setTo(1_000L)
    val running = FieldTimer().start(clock.now())
    clock.advanceBy(4_000L)

    val again = running.start(clock.now())

    assertSame(running, again)
    assertEquals(4_000L, again.elapsed(clock.now()))
  }

  @Test
  fun stop_acumulaElTramCorregut_iEsIdempotent() {
    clock.setTo(1_000L)
    val running = FieldTimer().start(clock.now())
    clock.advanceBy(3_000L)

    val stopped = running.stop(clock.now())

    assertFalse(stopped.isRunning)
    assertEquals(3_000L, stopped.accumulatedMs)
    // El temps mostrat ja no depèn del rellotge.
    clock.advanceBy(60_000L)
    assertEquals(3_000L, stopped.elapsed(clock.now()))
    assertSame(stopped, stopped.stop(clock.now()))
  }

  @Test
  fun diversesAturades_acumulenElsTrams() {
    clock.setTo(0L)
    var timer = FieldTimer()

    timer = timer.start(clock.now())
    clock.advanceBy(2_000L)
    timer = timer.stop(clock.now())
    clock.advanceBy(10_000L) // aturat: no compta
    timer = timer.start(clock.now())
    clock.advanceBy(3_500L)
    timer = timer.stop(clock.now())
    timer = timer.start(clock.now())
    clock.advanceBy(500L)
    timer = timer.stop(clock.now())

    assertEquals(6_000L, timer.accumulatedMs)
    assertEquals(6_000L, timer.elapsed(clock.now()))
  }

  @Test
  fun stopAmbCronometreEnMarxa_comptaElTramFinsAra() {
    clock.setTo(500L)
    val running = FieldTimer(accumulatedMs = 1_000L).start(clock.now())
    clock.advanceBy(250L)

    assertEquals(1_250L, running.elapsed(clock.now()))
    assertEquals(1_250L, running.stop(clock.now()).accumulatedMs)
  }
}
