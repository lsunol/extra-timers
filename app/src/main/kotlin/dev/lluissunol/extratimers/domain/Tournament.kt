package dev.lluissunol.extratimers.domain

/**
 * Estat immutable d'una jornada: els cronòmetres dels camps i, si la ronda de compte enrere ha
 * començat, el compte enrere de cada camp (nul si aquell camp no tenia temps).
 *
 * Totes les transicions són funcions pures `(estat, now) -> estat`: no guarden rellotge ni fan IO.
 */
data class Tournament(
  val fields: List<FieldTimer> = List(DEFAULT_FIELD_COUNT) { FieldTimer() },
  val countdowns: List<Countdown?> = List(DEFAULT_FIELD_COUNT) { null },
  /**
   * Cronòmetre creat i encara sense camp assignat (D-10, D-15): es crea aturat a zero, l'engega
   * l'organitzador i, en aturar-lo, el temps es desa al camp triat (D-11).
   */
  val pending: FieldTimer? = null,
) {
  init {
    require(fields.size in MIN_FIELD_COUNT..MAX_FIELD_COUNT) { "Nombre de camps fora de rang" }
    require(countdowns.size == fields.size) { "countdowns i fields han de tenir la mateixa mida" }
  }

  /** Nombre de camps del torneig (D-02). */
  val fieldCount: Int
    get() = fields.size

  /** Cert si la ronda de compte enrere està engegada (algun camp compta enrere). */
  val countdownRoundActive: Boolean
    get() = countdowns.any { it != null }

  /** Cert si hi ha un cronòmetre creat sense camp assignat (D-10). */
  val hasPending: Boolean
    get() = pending != null

  /** Camps sense cronòmetre: els únics on es pot assignar o moure un cronòmetre (D-11, D-13). */
  val freeFields: List<Int>
    get() = fields.indices.filter { !fields[it].hasTimer }

  /** Cert si hi ha ronda activa i tots els seus comptes enrere han arribat a zero. */
  fun allFinished(now: Long): Boolean =
    countdownRoundActive && countdowns.all { it == null || it.finished(now) }

  /** Camps amb temps acumulat > 0 (el comptador «Camps amb temps: n/N» de la capçalera). */
  fun activeFieldCount(now: Long): Int = fields.count { it.elapsed(now) > 0 }

  /** Cert si algun camp té temps acumulat (habilita «Final de jornada»). */
  fun hasActiveFields(now: Long): Boolean = activeFieldCount(now) > 0

  /**
   * Ajusta el nombre de camps (D-02) conservant els existents: trunca o afegeix camps a zero.
   * Si [count] és el nombre actual, retorna aquest mateix estat.
   */
  fun withFieldCount(count: Int): Tournament {
    require(count in MIN_FIELD_COUNT..MAX_FIELD_COUNT) { "Nombre de camps fora de rang" }
    if (count == fieldCount) return this
    return copy(
      fields = List(count) { fields.getOrElse(it) { FieldTimer() } },
      countdowns = List(count) { countdowns.getOrElse(it) { null } },
    )
  }

  /** Engega el cronòmetre del camp [index] (idempotent). */
  fun startField(index: Int, now: Long): Tournament = updateField(index) { it.start(now) }

  /** Atura el cronòmetre del camp [index] (idempotent). */
  fun stopField(index: Int, now: Long): Tournament = updateField(index) { it.stop(now) }

  /** Engega o atura el cronòmetre del camp [index] segons l'estat actual. */
  fun toggleField(index: Int, now: Long): Tournament =
    updateField(index) { if (it.isRunning) it.stop(now) else it.start(now) }

  /**
   * Final de jornada (D-04, D-08): atura tots els cronòmetres i engega el compte enrere de cada
   * camp amb temps acumulat > 0. Els temps acumulats **es conserven** (no es posen a zero).
   *
   * Si cap camp té temps, no hi ha res a comptar i retorna aquest mateix estat.
   */
  fun endDay(now: Long): Tournament {
    // Amb un cronòmetre sense camp, tancar la jornada perdria aquell temps: no es fa res (D-14).
    if (hasPending) return this
    val stopped = fields.map { it.stop(now) }
    if (stopped.none { it.elapsed(now) > 0 }) return this
    val newCountdowns = stopped.map { field ->
      field.elapsed(now).takeIf { it > 0 }?.let { Countdown(endsAt = now + it) }
    }
    return copy(fields = stopped, countdowns = newCountdowns)
  }

  /**
   * Atura la ronda de compte enrere conservant els temps acumulats dels camps (el botó «Atura
   * compte enrere» i el gest de retorn).
   */
  fun stopCountdown(): Tournament =
    if (!countdownRoundActive) this else copy(countdowns = List(fieldCount) { null })

  /** Posa tota la jornada a zero (D-02): cronòmetres aturats i sense comptes enrere. */
  fun resetDay(): Tournament {
    val alreadyReset = !countdownRoundActive && !hasPending && fields.all { it == FieldTimer() }
    if (alreadyReset) return this
    return Tournament(
      fields = List(fieldCount) { FieldTimer() },
      countdowns = List(fieldCount) { null },
    )
  }

  /**
   * Crea el cronòmetre pendent, **aturat a zero** (D-10): qui decideix començar a comptar és
   * l'organitzador, amb el botó «Inicia». Idempotent: si ja n'hi ha un, no en crea cap més (només
   * se'n pot crear un alhora) i retorna aquest mateix estat.
   */
  fun createPending(): Tournament = if (hasPending) this else copy(pending = FieldTimer())

  /** Engega el cronòmetre pendent (idempotent). */
  fun startPending(now: Long): Tournament {
    val timer = pending ?: return this
    val started = timer.start(now)
    return if (started == timer) this else copy(pending = started)
  }

  /**
   * Atura el cronòmetre pendent i en desa el temps al camp [index] (D-11).
   *
   * No fa res si no hi ha cronòmetre pendent o si el camp ja té cronòmetre: un camp no pot acabar
   * amb dos temps sumats per error.
   */
  fun commitPending(index: Int, now: Long): Tournament {
    val timer = pending ?: return this
    if (index !in fields.indices || fields[index].hasTimer) return this
    // Un temps de 0 ms deixaria el camp com a «lliure» i el cronòmetre desat desapareixeria; 1 ms
    // no es veu (la pantalla pinta segons) però manté el camp ocupat.
    val stopped = FieldTimer(accumulatedMs = timer.elapsed(now).coerceAtLeast(1L))
    return copy(
      fields = fields.toMutableList().also { it[index] = stopped },
      pending = null,
    )
  }

  /**
   * Mou el cronòmetre desat del camp [from] al camp [to], que ha d'estar lliure (D-13).
   *
   * Serveix per corregir el número de camp equivocat; si el cronòmetre corre, segueix corrent.
   */
  fun moveTimer(from: Int, to: Int): Tournament {
    if (from == to) return this
    if (from !in fields.indices || to !in fields.indices) return this
    if (!fields[from].hasTimer || fields[to].hasTimer) return this
    val moved = fields[from]
    return copy(
      fields = fields.toMutableList().also {
        it[to] = moved
        it[from] = FieldTimer()
      }
    )
  }

  /**
   * Primer camp lliure en el sentit [step] (+1 cap endavant, -1 cap enrere) a partir de [from],
   * circularment, o `null` si tots els camps tenen cronòmetre (D-11, D-13).
   *
   * Amb [from] `null` (encara no hi ha cap camp triat) comença pel primer camp d'aquell sentit.
   */
  fun nextFreeField(from: Int?, step: Int): Int? {
    require(step != 0) { "El sentit no pot ser 0" }
    val count = fieldCount
    val start =
      when {
        from != null -> from + step
        step > 0 -> 0
        else -> count - 1
      }
    for (offset in 0 until count) {
      val index = floorMod(start + offset * step, count)
      if (!fields[index].hasTimer) return index
    }
    return null
  }

  private fun floorMod(value: Int, modulus: Int): Int = ((value % modulus) + modulus) % modulus

  /**
   * Files de la pantalla de compte enrere (D-04), per pintar-les tal com van: primer els camps que
   * encara compten (el que acaba abans a dalt) i, al final, els acabats (spec de disseny §2: un
   * camp acabat baixa al final, no desapareix). Dins de cada grup l'ordre és estable (per camp).
   */
  fun countdownRows(now: Long): List<Row> =
    countdowns
      .mapIndexedNotNull { index, countdown ->
        countdown?.let { Row(fieldIndex = index, remainingMs = it.remaining(now)) }
      }
      .sortedWith(compareBy({ it.finished }, { it.remainingMs }))

  private fun updateField(index: Int, transform: (FieldTimer) -> FieldTimer): Tournament {
    if (index !in fields.indices) return this
    val updated = transform(fields[index])
    if (updated == fields[index]) return this
    return copy(fields = fields.toMutableList().also { it[index] = updated })
  }

  /** Fila de la llista de compte enrere: quin camp i quant li queda. */
  data class Row(val fieldIndex: Int, val remainingMs: Long) {
    /** Cert quan el camp ja ha arribat a zero. */
    val finished: Boolean
      get() = remainingMs == 0L
  }

  companion object {
    /** Camps per defecte d'una jornada nova (D-02). */
    const val DEFAULT_FIELD_COUNT: Int = 6

    const val MIN_FIELD_COUNT: Int = 1

    /** Límit de seguretat (no de producte): el nombre de camps el decideix l'organitzador. */
    const val MAX_FIELD_COUNT: Int = 99
  }
}
