# Extra Timers

Cronòmetres per a l'organitzador d'un **torneig de futbol botons**. Els partits d'una jornada
comencen i acaben alhora (temps corregut); quan l'organitzador ha d'aturar un partit per resoldre
un dubte, cronometra el temps perdut d'aquell camp. En el xiulet final de la jornada, un sol botó
engega els comptes enrere de tots els camps amb temps acumulat, i l'organitzador va camp a camp
xiulant el final.

Fet per a un sol usuari, sense comptes, xarxa ni backend: tot passa al telèfon.

## Què fa

- **Crea cronòmetres**: una icona gran els crea a 00:00 i els engega l'organitzador amb «Inicia»; el
  camp s'assigna després amb les fletxes (només camps lliures) i el temps es desa amb «Atura».
- **Camps**: nombre configurable (1…99); les files de la llista mostren el temps acumulat i, en
  tocar-les, es reprèn aquell camp o se'n corregeix el número amb les fletxes.
- **Final de jornada:** un sol botó engega alhora tots els comptes enrere amb temps > 0, ordenats
  pel que acaba abans, amb el número de camp ben gros. Des de la mateixa pantalla es pot aturar la
  ronda o eliminar tots els cronos per començar de nou.
- **Xiulet fiable:** servei en primer pla i alarmes exactes, així que sona encara que la pantalla
  s'apagui o el sistema entri en Doze. El volum és el **multimèdia**, no el d'alarma.
- Pantalla encesa durant el compte enrere, tema clar/fosc/sistema i estat que sobreviu a la mort
  del procés.

## Instal·lació

Descarrega l'APK signat de l'última versió a [Releases](https://github.com/lsunol/extra-timers/releases) i instal·la'l
(`dev.lluissunol.extratimers`, Android 10 o superior). Fora de Google Play: caldrà permetre
«instal·lar apps desconegudes» per a la font d'on surti l'APK.

## Compilació

```bash
./gradlew :app:assembleDebug        # APK de debug
./gradlew :app:testDebugUnitTest    # tests de domini i ViewModel
./gradlew :app:connectedAndroidTest # tests instrumentats (dispositiu o emulador)
```

Kotlin + Jetpack Compose + Material 3, un sol mòdul `:app`, `minSdk 29`, `compileSdk 36`.
El build de release espera el keystore fora del repositori
(`~/.android-signing/dev.lluissunol/keystore.properties` o `DEV_LLUISSUNOL_SIGNING_PROPERTIES`);
sense keystore, `assembleDebug` segueix funcionant.

## Estructura

| Camí | Contingut |
|---|---|
| `app/src/main/kotlin/.../domain/` | Model pur de temps (rellotge injectable, sense Android) |
| `app/src/main/kotlin/.../data/` | Persistència mínima amb `SharedPreferences` i còdec versionat |
| `app/src/main/kotlin/.../service/` | Servei en primer pla, alarmes exactes i xiulet |
| `app/src/main/kotlin/.../ui/` | Pantalles Compose, tema M3 i ViewModel |
| `docs/design/` | Especificació de disseny i icona |
| `docs/versions.md` | Registre de versions i com recuperar-ne una |
| `AGENTS.md` | Decisions de producte (D-01…D-09) i convencions del projecte |

## Versions

Versió actual: **2.0.0** (etiqueta `v2.0.0`). Per recuperar una versió concreta:

```bash
git switch -c la-meva-copia v1.0.0
```

Vegeu [`docs/versions.md`](docs/versions.md).

## Llicència

Codi sota [Apache License 2.0](LICENSE). Els agents, skills i recursos de tercers que viuen al
repositori (carpeta `.agents/skills/`, export de disseny de referència) tenen les seves pròpies
llicències: vegeu [`NOTICE`](NOTICE). El xiulet (`app/src/main/res/raw/whistle.ogg`) és un so
sintetitzat per a aquest projecte amb `ffmpeg` (vegeu `scripts/generate-whistle.sh`).
