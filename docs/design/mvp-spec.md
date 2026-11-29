# MVP — Temps afegit (Extra Timers) · Especificació de disseny

Context: un sol organitzador (D-01), dempeus, amb pressa, amb una mà, sovint a ple sol.
Totes les xifres de temps: tabulars (sense salts d'amplada), `mm:ss` (o `h:mm:ss` si ≥1 h).
Una sola Activity, Material 3, tema actual del projecte (`ui/theme/`: paleta fixa,
`dynamicColor=false`, clar/fosc segons sistema o forçat per l'organitzador a la configuració).
No afegir colors ni tipografies noves de moment: completar `Type.kt` només amb els estils
d'aquesta spec.

## Principis globals

- Jerarquia: 1) estat + temps del camp actual, 2) acció principal, 3) context (resta de camps).
- Táctil: accions principals ≥56 dp d'alçada; fletxes ≥56×56 dp; separació entre objectius ≥8 dp.
- Contrast mínim 4.5:1 en text normal, 7:1 en temps i números de camp (sol: preferir sempre
  `onSurface`/`onPrimary` sobre `onSurfaceVariant` per a allò crític; res de grisos clars).
- L'estat no depèn només del color: el text del botó principal (`Inicia`/`Atura`) diu si el camp
  corre, i a les files del compte enrere l'acabat és icona + text ("Acabat"). No hi ha pastilla
  d'estat: el botó ja és l'estat i l'acció alhora.
- Mides mínimes: text corrent 16 sp; secundari 14 sp; mai res per sota de 12 sp.
- `contentDescription` en català a icones i botons; focus visible en navegació externa.

## 1. Pantalla principal (D-02, D-03, D-08)

Jerarquia vertical (columna, `padding` 16 dp, `safeDrawing`):

1. Capçalera (56 dp): icona de l'app (`drawable/ic_app_icon`, 32 dp, **sense tint**: la identitat
   «A · Añadido» ja porta els colors) · nom `Temps afegit` (títol gran, 22 sp, `onSurface`) ·
   paperera de reinici (`ic_delete`, `IconButton` 48 dp, `onSurfaceVariant`, `contentDescription`
   «Reinicia jornada») **immediatament a l'esquerra** de la roda dentada · roda dentada 48 dp
   (`onSurfaceVariant`, `contentDescription` «Configuració») que obre el diàleg de configuració.
   **No** hi ha comptador «Camps amb temps: n/N» ni cap fila extra sota la capçalera.
   La paperera és l'única acció de reinici de la jornada (obre el diàleg de confirmació) i queda
   **desactivada** (`onSurface` 38 %, no clicable) quan no hi ha res a reiniciar: cap camp amb temps
   acumulat ni ronda de compte enrere activa. No s'amaga: la posició és estable i no balla.
2. Hero del camp actual (targeta `surfaceContainer`, `corner` 16 dp, `padding` 20 dp):
   - Fila del títol: fletxa esquerra ‹ + `Camp 4` centrat + fletxa dreta ›, tot a la mateixa fila.
     Títol 40 sp, negreta, `onSurface`; és l'element més gran. Fletxes 56×56 dp (`IconButton` amb
     `surfaceVariant`, icona 32 dp): anterior/següent camp; ciclen. Amb **1 sol camp** les fletxes
     s'amaguen (no deshabilitades: no han de semblar trencades) i el títol queda igualment centrat.
   - Temps acumulat: 72 sp, negreta, tabular, `onSurface`, **centrat horitzontalment** a l'hero
     (corrent: idèntic, mateix color).
   - Botó principal play/pausa: `FilledButton`, amplada completa, 64 dp d'alçada, icona 28 dp +
     text 20 sp: `Inicia` (play) / `Atura` (pausa). Color `primary`/`onPrimary`.
3. Llista dels camps amb temporitzador (12 dp de separació): llista/grid de files de 56 dp amb el
   número de camp 24 sp negreta (`onSurface`), temps 24 sp tabular a la dreta i marcador 8 dp
   `primary`. **Només s'hi llisten els camps que tenen temporitzador** (`isRunning` o
   `elapsed > 0`): la jornada comença amb la llista buida i cada camp hi apareix en prémer `Inicia`
   (encara que el temps sigui `00:00`, atenuat `onSurfaceVariant`, sense marcador). Ordre sempre per
   número de camp; la fila del camp seleccionat es destaca amb `surfaceContainerHigh`. Tocar una fila
   selecciona aquell camp (mateix efecte que fletxes).
4. Configuració (roda dentada): `AlertDialog` amb títol «Configuració» (el contingut fa scroll si no
   hi cap amb font gran). Dues seccions, en aquest ordre:
   1. **Nombre de camps**: etiqueta «Nombre de camps» i una fila amb dos botons grans **−** / **+**
      (`FilledTonalIconButton` 48×48 dp; `contentDescription` «Menys camps» / «Més camps») i el valor
      en plural («N camps») al mig. El − es desactiva a 1 i el + a 99 (límit de seguretat; el nombre de camps el decideix l'organitzador).
   2. **Tema**: etiqueta «Tema» i tres files seleccionables (`selectableGroup` + `RadioButton`),
      «Sistema» / «Clar» / «Fosc», 48 dp d'alçada mínima cadascuna i **tota la fila** com a objectiu
      (no només el cercle). «Sistema» és el valor per defecte i el que segueix el tema del telèfon;
      «Clar» i «Fosc» el forcen. Són opcions i no un commutador perquè «Sistema» no és el contrari de
      res i el triat s'ha de poder llegir sense obrir res més.
   [Cancel·la / Desa] al peu. L'estat és local: **res** no s'aplica fins a confirmar amb «Desa», i
   «Cancel·la» descarta els dos canvis alhora. Prèmer botons grans és més segur amb una mà i guant
   que arrossegar una barra.
5. Peu fix: botó `Final de jornada` (`FilledTonalButton` o `OutlinedButton` amb `error`? No:
   `primaryContainer`/`onPrimaryContainer`), amplada completa, 56 dp, icona bandera 24 dp,
   text 18 sp. Deshabilitat (`onSurface` 38 % sobre `surfaceContainerHighest`) si cap camp >0.

Estats: `aturat` (0 o acumulat sense córrer) i `corrent`; si es prem «Final de jornada» amb un
cronòmetre corrent, aquest s'atura i compta (D-08). Confirmació prèvia amb diàleg simple
(veure textos): «En iniciar el compte enrere no es podrà cronometrar més.» [Cancel·la / Inicia].

1 camp: fletxes ocultes al títol de l'hero i, quan no hi ha cap temporitzador, la llista queda
buida; l'hero guanya 24 dp de `padding`. Amb molts camps (p. ex. 99): l'hero queda fix dalt i només la llista fa
scroll intern (2 columnes si amplada ≥600 dp, 1 si no).

Horitzontal (amplada > alçada): dues columnes, hero compacte a l'esquerra (fila `‹ Camp N ›` amb
fletxes de 40 dp, temps 40 sp centrat, botó 56 dp) i llista a la dreta; el peu `Final de jornada`
segueix a baix i amplada completa. La paperera de reinici ja viu a la capçalera, així que en
horitzontal no cal cap fila extra (la capçalera és la mateixa en les dues orientacions).

## 2. Pantalla de compte enrere (D-04, D-05)

Jerarquia vertical sense capçalera ni avisos: el que cal saber (quina li queda, qui ha acabat) ja és
a cada fila. `FLAG_KEEP_SCREEN_ON` es manté mentre dura el compte enrere; en apagar manualment la
pantalla, el servei continua (D-05).

1. Llista (principal): files de 72 dp, ordenades pel que acaba abans (D-04), `LazyColumn`.
   Cada fila: número de camp 32 sp negreta (`onSurface`, mínim 56 dp d'amplada, alineat a
   l'esquerra per a lectura ràpida), nom 14 sp, temps restant 40 sp tabular a la dreta
   (`onSurface`). Primera fila destacada: fons `primaryContainer` (mateix text, no canvia mida).
   Camp acabat: fila amb fons `surfaceContainer`, temps `00:00`, icona check 24 dp `primary` +
   etiqueta «Acabat» 16 sp; baixa al final de la llista (no desapareix: l'organitzador ha d'anar-hi).
2. Peu fix (56 dp + `safeDrawing`): botó `Atura compte enrere` (`OutlinedButton`, `error`/
   `onError` només per al text/icona), 56 dp, text 18 sp. Atura tots els comptes i torna a la
   pantalla principal conservant els temps acumulats. Gest de retorn del sistema = mateix efecte.
   No hi ha pausa individual per camp ni reinici: si s'atura, es torna a començar des de l'hero.

Estats per fila: `corrent` (temps >0), `acabat` (=0, check + «Acabat»). No hi ha capçalera
global: quan tots els camps són a 0 el peu passa a `Nova jornada` (icona reinici, `primary`), que
posa la jornada a zero (`resetDay`) i torna a la pantalla principal amb tots els cronòmetres a 0 i
la llista buida (estat inicial). El gest de retorn fa llavors la mateixa acció que el botó.

1 camp: una sola fila gran (tipografia 48 sp per al temps) i sense scroll. Molts camps (p. ex. 99): files de
64 dp, scroll; la primera fila (la que acaba abans) sempre visible en obrir la pantalla.

## Clar / fosc i sol

Claris: `surface` fons, `onSurface` text, `primary` acció. Fosc: mateixos rols de `DarkColorScheme`
(`primaryDark 0xFF87CFF9` sobre `surfaceDark 0xFF101416`: contrast >7:1). A ple sol: temps i
números sempre en `onSurface`/`onPrimary` (mai `onSurfaceVariant` a l'hero ni a les files amb
temps); botons amb fons sòlid, no transparents. Provar amb brillo al 50 %.

**Tema forçat i barres del sistema.** El tema efectiu el resol una sola funció pura
(`ThemeMode.isDark(systemInDarkTheme)`): `Sistema` → el del telèfon, `Clar` → sempre clar, `Fosc` →
sempre fosc. Com que `enableEdgeToEdge()` decideix la iconografia de les barres d'estat i navegació
quan es crea l'Activity i a partir del tema **del sistema**, amb un tema forçat cal repetir-ho a mà:
`WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme` (i
`isAppearanceLightNavigationBars`) dins d'un `SideEffect` a l'arrel Compose. Si no, amb «Fosc» i el
sistema en clar les icones de la barra d'estat quedarien fosques sobre fons fosc (invisibles), i a
l'inrevés amb «Clar» i el sistema en fosc.

## Icona

Identitat «A · Añadido» (detall a `docs/design/app-icon.md`): launcher adaptatiu amb
`drawable/ic_launcher_background.xml` + `ic_launcher_foreground.xml` (i `ic_launcher_monochrome.xml`
per al tema monocrom). A la capçalera es fa servir `drawable/ic_app_icon.xml`: la mateixa icona amb
cantonades arrodonides, 32 dp i **sense tint** (porta el fons fosc i els traços blau/blanc).
L'antic cronòmetre `drawable/ic_timer.xml` s'ha eliminat: capçalera i launcher comparteixen la
mateixa identitat.

## Textos per a `strings.xml` (català, D-07)

- `app_name`: «Temps afegit» (també el label del launcher) · `camp`: «Camp %1$d»
- `settings`: «Configuració» (`contentDescription` de la roda dentada) · `settings_title`:
  «Configuració» (títol del diàleg) · `field_count_label`: «Nombre de camps» ·
  `field_count_decrease`: «Menys camps» · `field_count_increase`: «Més camps»
- `theme_label`: «Tema» · `theme_system`: «Sistema» · `theme_light`: «Clar» · `theme_dark`: «Fosc»
- `status_finished`: «Acabat» (a les files del compte enrere; no hi ha «Aturat»/«Corrent»)
- `start`: «Inicia» · `pause`: «Atura» · `previous_camp`: «Camp anterior» · `next_camp`: «Camp següent»
- `end_of_day`: «Final de jornada» · `reset_day`: «Reinicia jornada» (només `contentDescription`
  de la paperera: no hi ha text visible de reinici)
- `confirm_end_title`: «Iniciar el compte enrere?» · `confirm_end_message`: «No es podrà
  cronometrar més temps. Els camps amb temps començaran a comptar enrere.»
- `cancel`: «Cancel·la» · `confirm_start`: «Inicia» · `save`: «Desa»
- `stop_countdown`: «Atura compte enrere» · `new_day`: «Nova jornada»
- `all_finished`: «Tots els camps han acabat» (només a la notificació del servei)
- Temps: `time_format`: «%1$02d:%2$02d» (mm:ss) · `time_format_hours`: «%1$d:%2$02d:%3$02d» (h:mm:ss)

## Què NO s'ha de fer

- Cap decoració, il·lustració, imatge de fons, gradient ni animació decorativa; cap pantalla,
  pestanya o navegació extra (D-06: sense historial, exportació ni ajust manual, D-03).
- Cap animació de transició entre estats excepte el feedback d'estat premut de M3; res de
  xifres que canviïn d'amplada ni de comptadors animats.
- No usar color dinàmic ni altres paletes: la del tema actual és suficient i estable al sol.
- No confiar en el color sol per a l'estat; no posar accions principals en menys de 56 dp;
  no amagar «Final de jornada» en un menú.
