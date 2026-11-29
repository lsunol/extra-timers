# MVP — Extra Timers · Especificació de disseny

Context: un sol organitzador (D-01), dempeus, amb pressa, amb una mà, sovint a ple sol.
Totes les xifres de temps: tabulars (sense salts d'amplada), `mm:ss` (o `h:mm:ss` si ≥1 h).
Una sola Activity, Material 3, tema actual del projecte (`ui/theme/`: paleta fixa,
`dynamicColor=false`, clar/fosc segons sistema). No afegir colors ni tipografies noves
de moment: completar `Type.kt` només amb els estils d'aquesta spec.

## Principis globals

- Jerarquia: 1) estat + temps del camp actual, 2) acció principal, 3) context (resta de camps).
- Táctil: accions principals ≥56 dp d'alçada; fletxes ≥56×56 dp; separació entre objectius ≥8 dp.
- Contrast mínim 4.5:1 en text normal, 7:1 en temps i números de camp (sol: preferir sempre
  `onSurface`/`onPrimary` sobre `onSurfaceVariant` per a allò crític; res de grisos clars).
- No depèn només del color per a l'estat: sempre icona + text ("Aturat"/"Corrent"/"Acabat").
- Mides mínimes: text corrent 16 sp; secundari 14 sp; mai res per sota de 12 sp.
- `contentDescription` en català a icones i botons; focus visible en navegació externa.

## 1. Pantalla principal (D-02, D-03, D-08)

Jerarquia vertical (columna, `padding` 16 dp, `safeDrawing`):

1. Capçalera (56 dp): títol `Extra Timers` (títol gran, 22 sp) · comptador de jornada a la dreta
   («Camps amb temps: 3/8», 14 sp, `onSurfaceVariant`).
2. Hero del camp actual (targeta `surfaceContainer`, `corner` 16 dp, `padding` 20 dp):
   - `Camp 4` + nom opcional (D-02): 40 sp, negreta, `onSurface`. És l'element més gran.
   - Estat: pastilla 32 dp d'alçada amb icona 20 dp + text 16 sp: `Aturat` (`secondaryContainer`/
     `onSecondaryContainer`) o `Corrent` (`primaryContainer`/`onPrimaryContainer`, icona pausa).
   - Temps acumulat: 72 sp, negreta, tabular, `onSurface` (corrent: idèntic, mateix color).
   - Fletxes ‹ › (56×56 dp, `IconButton` amb `surfaceVariant`): anterior/següent camp; ciclen.
   - Botó principal play/pausa: `FilledButton`, amplada completa, 64 dp d'alçada, icona 28 dp +
     text 20 sp: `Inicia` (play) / `Atura` (pausa). Color `primary`/`onPrimary`.
3. Vista compacta de tots els camps (12 dp de separació): llista/grid de files de 56 dp:
   número de camp 24 sp negreta (`onSurface`), nom 14 sp, temps 24 sp tabular a la dreta.
   Temps 0: temps atenuat (`onSurfaceVariant`) i sense marcador; temps >0: marcador 8 dp
   `primary` + temps `onSurface`. Tocar una fila selecciona aquell camp (mateix efecte que fletxes).
4. Peu fix: botó `Final de jornada` (`FilledTonalButton` o `OutlinedButton` amb `error`? No:
   `primaryContainer`/`onPrimaryContainer`), amplada completa, 56 dp, icona bandera 24 dp,
   text 18 sp. Deshabilitat (`onSurface` 38 % sobre `surfaceContainerHighest`) si cap camp >0.

Estats: `aturat` (0 o acumulat sense córrer) i `corrent`; si es prem «Final de jornada» amb un
cronòmetre corrent, aquest s'atura i compta (D-08). Confirmació prèvia amb diàleg simple
(veure textos): «En iniciar el compte enrere no es podrà cronometrar més.» [Cancel·la / Inicia].

1 camp: fletxes ocultes (no deshabilitades: no han de semblar trencades) i vista compacta
reduïda a una sola fila informativa; l'hero guanya 24 dp. 12 camps: l'hero queda fix dalt i
només la vista compacta fa scroll intern (2 columnes si amplada ≥600 dp, 1 si no).

## 2. Pantalla de compte enrere (D-04, D-05)

Jerarquia vertical; avís persistent a dalt (banner 48 dp, `tertiaryContainer`/`onTertiaryContainer`,
icona 20 dp + text 14 sp): «La pantalla no s'apagarà. Se sonarà un xiulet a cada camp que arribi
a zero.» (`FLAG_KEEP_SCREEN_ON` mentre dura; en apagar manualment, el servei continua, D-05.)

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

Estats per fila: `corrent` (temps >0), `acabat` (=0, check + «Acabat»); globalment: «corrent»
fins que tots són 0, llavors capçalera «Tots els camps han acabat» i el botó passa a «Torna».

1 camp: una sola fila gran (tipografia 48 sp per al temps) i sense scroll. 12 camps: files de
64 dp, scroll; la primera fila (la que acaba abans) sempre visible en obrir la pantalla.

## Clar / fosc i sol

Claris: `surface` fons, `onSurface` text, `primary` acció. Fosc: mateixos rols de `DarkColorScheme`
(`primaryDark 0xFF87CFF9` sobre `surfaceDark 0xFF101416`: contrast >7:1). A ple sol: temps i
números sempre en `onSurface`/`onPrimary` (mai `onSurfaceVariant`); pastilles d'estat amb fons
sòlid (no només vora); botons amb fons sòlid, no transparents. Provar amb brillo al 50 %.

## Textos per a `strings.xml` (català, D-07)

- `app_name`: «Extra Timers» · `camp`: «Camp %1$d» · `camp_with_name`: «Camp %1$d · %2$s»
- `status_stopped`: «Aturat» · `status_running`: «Corrent» · `status_finished`: «Acabat»
- `start`: «Inicia» · `pause`: «Atura» · `previous_camp`: «Camp anterior» · `next_camp`: «Camp següent»
- `fields_with_time`: «Camps amb temps: %1$d/%2$d» · `end_of_day`: «Final de jornada»
- `confirm_end_title`: «Iniciar el compte enrere?» · `confirm_end_message`: «No es podrà
  cronometrar més temps. Els camps amb temps començaran a comptar enrere.»
- `cancel`: «Cancel·la» · `confirm_start`: «Inicia» · `countdown_banner`: «La pantalla no
  s'apagarà. Se sonarà un xiulet a cada camp que arribi a zero.»
- `stop_countdown`: «Atura compte enrere» · `all_finished`: «Tots els camps han acabat» · `back`: «Torna»
- Temps: `time_format`: «%1$02d:%2$02d» (mm:ss) · `time_format_hours`: «%1$d:%2$02d:%3$02d» (h:mm:ss)

## Què NO s'ha de fer

- Cap decoració, il·lustració, imatge de fons, gradient ni animació decorativa; cap pantalla,
  pestanya o navegació extra (D-06: sense historial, exportació ni ajust manual, D-03).
- Cap animació de transició entre estats excepte el feedback d'estat premut de M3; res de
  xifres que canviïn d'amplada ni de comptadors animats.
- No usar color dinàmic ni altres paletes: la del tema actual és suficient i estable al sol.
- No confiar en el color sol per a l'estat; no posar accions principals en menys de 56 dp;
  no amagar «Final de jornada» en un menú.
