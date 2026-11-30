# AGENTS.md — Extra Timers

Font única d'instruccions per a qualsevol agent (pi, opencode, Claude Code, Copilot).
`CLAUDE.md` només hi remet. Instruccions globals de l'usuari: `~/AGENTS.md`.

## Què és

App Android per a l'**organitzador d'un torneig de futbol botons** (un sol usuari). Els partits
d'una jornada comencen i acaben alhora (temps corregut). Quan l'organitzador atura un partit per
resoldre un dubte, cronometra aquell temps perdut al camp corresponent. En sonar el xiulet final
de la jornada, un sol botó engega el **compte enrere** de tots els camps amb temps acumulat, i
l'organitzador va de camp en camp a xiular el final.

**Keep it simple:** una eina, sense floritures, que aprofiti la pantalla i sigui estètica.

## Decisions del producte (vinculants; cita-les per ID)

- **D-01** Un sol usuari, sense comptes, xarxa ni backend.
- **D-02** Torneig = nombre fix de camps (Camp 1…N, nom opcional). Cada jornada es posa a zero.
- **D-03** Pantalla principal: indicador gran del camp actual + fletxes per navegar entre camps +
  botó play/pausa que engega o continua el cronòmetre de temps extra d'aquell camp. Cada aturada
  és un engegar/aturar; un camp pot acumular diverses aturades. **Sense ajust manual** (de moment).
- **D-04** Un sol botó de final de jornada engega alhora tots els comptes enrere dels camps amb
  temps > 0. Llista ordenada pel que **acaba abans** (primer a dalt), amb el número de camp molt
  visible.
- **D-05** Durant el compte enrere la pantalla no s'apaga sola; si l'usuari l'apaga, tot continua
  corrent i **sona un xiulet** quan cada camp arriba a zero (servei en primer pla + alarmes exactes).
- **D-06** Sense historial ni exportació.
- **D-07** UI en català. APK instal·lat a mà (sense Play Store), signat amb el keystore
  compartit `dev.lluissunol` (skill `lluissunol-apk-signing`); `applicationId dev.lluissunol.extratimers`.

- **D-08** Si un cronòmetre de camp està en marxa quan es prem el final de jornada, s'atura i el
  temps acumulat fins aquell moment compta per al compte enrere.
- **D-09** El xiulet sona amb el **volum multimèdia** (`AudioAttributes.USAGE_MEDIA`), no el d'alarma
  (té prioritat sobre la proposta `USAGE_ALARM` de la skill `android-reliable-timers`).

### v2.0.0 (branca `feature/v2.0.0`; substitueix el flux de D-03)

- **D-10** El cronòmetre es **crea**: a l'inici (i quan no n'hi ha cap de seleccionat) l'hero mostra
  una icona gran de crear; en prémer-la apareix un crono a 00:00 **aturat i sense camp** (el títol diu
  «Camp no seleccionat») i el compta l'organitzador amb el botó «Inicia». Quan l'hero ja mostra un
  cronòmetre, el «+» de la capçalera permet crear-ne un altre. No es pot crear si no queda cap camp
  lliure: quedaria encallat sense poder-lo assignar.
- **D-17** A la pantalla de compte enrere hi ha **«Eliminar tots els cronos»**: un botó ple en vermell
  amb la paperera, sota d'«Atura compte enrere», per sortir de la ronda sense esperar que s'acabi (posa
  tota la jornada a zero, conservant els camps). Demana confirmació. Quan tots els camps han acabat no
  surt: el peu ja és «Nova jornada».
- **D-16** El **reinici de jornada** no és a la capçalera (la paperera al costat del «+» confonia):
  viu dins de Configuració, en vermell i amb confirmació, i només és accionable si hi ha alguna cosa a
  reiniciar.
- **D-11** Les fletxes naveguen **només pels camps lliures** i assignen el camp del crono; «Atura»
  queda desactivat fins que hi ha camp triat, i en prémer'l es desa el temps en aquell camp.
- **D-12** Per incrementar el temps d'un camp es toca la seva fila de la llista; llavors el botó
  principal passa a «Reprèn» (o «Atura» si corre).
- **D-13** Amb un crono desat seleccionat, les fletxes el **mouen** al següent/anterior camp lliure
  i ho desen a l'instant (per corregir un número equivocat). Mai a un camp ocupat.
- **D-14** «Final de jornada» queda desactivat mentre hi ha un crono sense camp.
- **D-15** El crono sense camp **es desa** (sobreviu a la mort del procés); la selecció de camp no.

Detall d'estats, transicions i fora d'abast: `docs/design/v2-spec.md`. Implementació: `Tournament.pending`,
`TimersUiState.selectedField: Int?`, codec `extra-timers-state/2` (llegeix també el `/1`).

## Stack i convencions

- Kotlin + Jetpack Compose + Material 3, una sola Activity, un mòdul `:app`. Projecte creat amb
  `android create empty-activity` (skill `android-cli`) o plantilla equivalent; AGP/Gradle actuals.
- `targetSdk` el més recent instal·lat; `minSdk 29` (provisional).
- Estat: ViewModel + `StateFlow`; persistència petita amb DataStore/SharedPreferences. **No** Room,
  Hilt/Koin, WorkManager, Firebase, analítica ni navegació complexa.
- Temps: skill `android-reliable-timers` (marques de temps `elapsedRealtime`, model pur amb
  rellotge injectable i tests JUnit, un sol ticker per pantalla).
- Textos a `res/values/strings.xml` (català).
- Validació: `./gradlew :app:testDebugUnitTest` i `:app:assembleDebug`. Emulador: AVD `opentv36`
  (Pixel 6, API 36) — veure l'agent `android-qa`.
- **Mai** matar processos per nom (`node.exe`…): el harness és Node. Només per PID.

## Pressupost i models (requisit del projecte)

Límit: **≤ 10 € a OpenRouter** per a tot el projecte (~100 M tokens previstos). A
arbitratge-mobile la sortida va ser < 1 % dels tokens: el cost el marca l'**entrada** i, sobretot,
el preu de **lectura de memòria cau** (cache read). Per això:

| Ús | Model | Proveïdor / qui paga | Per què |
|---|---|---|---|
| **Orquestrador** (sessió principal) | `deepseek/deepseek-v4.1-flash-1017` · medium | OpenRouter | Cache read 0,003 $/M, entrada 0,15, sortida 0,6: ~2,5–5 $ per 100 M tokens. AA 32 |
| `android-developer`, `android-qa`, builtins (`scout`, `worker`…) | el mateix | OpenRouter | Mateix motiu |
| `reviewer` | `claude-sonnet-5-5` · high | Subscripció Claude | Família diferent de l'implementador, AA 55; no gasta d'OpenRouter |
| `ui-designer` | `meta/muse-ember` · medium | OpenRouter | 0,1 / 0,004 (cache) / 0,5 $/M; AA 36, Design Arena UI 1303, multimodal (captures) |
| `oracle` | `claude-opus-5-5` · high | Subscripció Claude | Molt excepcional |

Regles d'estalvi per a l'orquestrador:
- Feina petita: fes-la tu mateix; delega quan aïllar context compensi (QA, revisió, disseny).
- Sessió nova per funcionalitat; no enganxis logs ni fitxers sencers; llegeix amb `offset/limit`.
- DeepSeek dobla preu entre setmana 01–04 i 06–10 UTC (02–05 i 07–11 h a Espanya a l'hivern).
- **Prohibit** com a orquestrador o treballador: models amb sortida cara o sense descompte de
  memòria cau (ex. `glm-5.3`: cache read ≈ preu d'entrada → ~8 $/100 M; `kimi-k3.1-pro`,
  `deepseek-v4-pro`, `gpt-6.1-terra` o Opus via OpenRouter).
- Si encallat: una passada de `reviewer`; si continua, `oracle` (avisa l'usuari abans).
- GitHub Copilot: **no l'usis** fins que l'usuari ho digui (crèdits esgotats fins a l'1 de desembre).
- Seguiment: `node ~/.agents/ai-build/skills/ai-build-tracking/scripts/tracker.mjs status`.

## Flota d'agents

Originals a `.agents/agents/*.md`. **No editis les còpies** de cada harness: edita l'original i
executa `node scripts/sync-agents.mjs` (genera `.pi/agents/`, `.opencode/agent/`,
`.claude/agents/`, `.github/agents/`).

| Agent | Model | Rol |
|---|---|---|
| `android-developer` | deepseek-v4.1-flash-1017 · medium | Implementa codi, tests i build |
| `android-qa` | deepseek-v4.1-flash-1017 · low | Emulador: fluxos, captures, pantalla apagada/Doze/mort de procés; no edita |
| `ui-designer` | OpenRouter muse-ember · medium | Especificacions i revisió visual a `docs/design/`; no implementa |
| `reviewer` | Claude sonnet-5-5 · high | Revisió de codi i lògica de temps; no edita |
| `oracle` | Claude opus-5-5 · high | Segona opinió excepcional |

Builtins de pi (`scout`, `researcher`, `worker`, `delegate`…) → DeepSeek via `.pi/settings.json`.

Flux recomanat per funcionalitat: (pantalla nova → `ui-designer`) → `android-developer` →
`android-qa` → `reviewer` → commit.

## Skills

Projecte (`.agents/skills/`, `skills-lock.json`): `compose-state-and-effects`,
`kotlin-concurrency-and-flow` (chrisbanes/skills), `android-cli` (android/skills, Google),
`ui-ux-pro-max`. Globals (`~/.agents/skills/`): `android-reliable-timers` (pròpia),
`mobile-android-design`, `edge-to-edge`, `compose-ui-testing-patterns`, `testing-setup`,
`lluissunol-apk-signing`, `agp-9-upgrade`. Restaurar les de projecte: `npx skills experimental_install`.

## Llicència

Codi sota **Apache License 2.0** (`LICENSE`). Els components de tercers (skills a
`.agents/skills/`, export de disseny de referència) mantenen les seves llicències i
s'atribueixen a `NOTICE`: si redistribueixes el repositori, no esborris aquest fitxer.

## Versions

Cada versió es marca amb una etiqueta de git `vX.Y.Z` sobre `main` (versió actual: **1.0.0**).
Registre i com recuperar-ne una: `docs/versions.md`. En tancar una versió, pugeu `versionCode`
(+1) i `versionName` a `app/build.gradle.kts`, actualitzeu la taula i etiqueteu el commit.

## Seguiment del projecte

`ai-build-tracking` actiu (slug `extra-timers`). El tancament del MVP el decideix l'usuari.
