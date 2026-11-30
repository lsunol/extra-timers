# Extra Timers 2.0 — crear cronòmetre i assignar-lo a un camp

Canvi de model respecte la 1.0.0: el cronòmetre deixa de ser una propietat del camp i passa a ser
un objecte que **es crea** i que després s'**assigna** a un camp. Això és el que permet arrencar a
comptar sense haver triat camp i corregir el número si l'organitzador s'ha equivocat.

## Decisions (vinculants)

- **D-10 — Crear.** En arrencar la jornada (o després d'un reinici) l'hero no mostra cap camp: hi ha
  una icona gran de «crear» que, en prémer-la, deixa un cronòmetre a 00:00 **aturat** i sense camp.
  No compta fins que l'organitzador prem «Inicia»: primer es crea, després es decideix quan comença.
  Mentre no té camp, el títol diu «Camp no seleccionat».
- **D-10b — Sense camp lliure no es crea.** Un cronòmetre sense cap camp on anar no es pot aturar ni
  desar: deixaria l'organitzador encallat. El «+» i la icona gran es desactiven quan tots els camps
  tenen cronòmetre (o hi ha un pendent), i l'hero ho explica.

- **D-11 — Assignar i desar.** Mentre el cronòmetre no té camp, les fletxes naveguen **només** pels
  camps lliures (sense cronòmetre). «Atura» queda desactivat fins que hi ha un camp triat; en
  prémer'l, el temps es desa en aquell camp i el cronòmetre passa a ser el d'aquell camp.
- **D-12 — Reprendre.** Per incrementar el temps d'un camp es toca la seva fila de la llista: l'hero
  el mostra i el botó principal passa a «Reprèn» (o «Atura» si ja corre).
- **D-13 — Corregir el número.** Amb un cronòmetre ja assignat seleccionat, les fletxes **mouen** el
  cronòmetre al següent/anterior camp lliure i ho desen a l'instant. Mai no se selecciona ni es mou
  a un camp que ja té cronòmetre; si no queda cap camp lliure, les fletxes es desactiven. Tocar una
  fila de la llista és l'única manera de canviar de camp amb cronòmetre.
- **D-14 — Final de jornada.** El botó queda desactivat mentre hi ha un cronòmetre sense camp: si
  no, aquell temps es perdria en silenci.
- **D-15 — El cronòmetre sense camp es desa** (sobreviu a la mort del procés i a la rotació) com la
  resta de l'estat de la jornada. La selecció de camp, en canvi, no es desa: en tornar a obrir
  l'app, si hi ha un cronòmetre sense camp es mostra així i l'organitzador torna a triar.

L'hero **no porta text d'ajuda**: el botó principal i les fletxes ja diuen què es pot fer, i un text
variable feia créixer el bloc de dalt (el camp i el temps han de quedar sempre a lloc).

Aquestes decisions **substitueixen el flux de D-03** (play/pausa sobre el camp seleccionat): es
manté l'hero de dalt amb fletxes i la llista de baix, però les fletxes ja no serveixen per navegar
entre tots els camps, sinó per assignar o moure el cronòmetre actual.

## Estats de l'hero (part de dalt)

| Estat | Títol | Botó principal | Fletxes |
|---|---|---|---|
| Cap cronòmetre | (icona gran de crear) | «Crea un cronòmetre» | amagades |
| Crono nou aturat | «Camp no seleccionat» | «Inicia» | només camps lliures |
| Cap camp lliure | (o «Camp no seleccionat») | desactivat | amagades |
| Sense camp | «Camp no seleccionat» | «Atura» desactivat | només camps lliures |
| Amb camp (sense desar) | «Camp N» | «Atura» | mouen l'assignació |
| Camp corrent | «Camp N» | «Atura» | mouen el cronòmetre a un altre camp lliure |
| Camp aturat | «Camp N» | «Reprèn» | mouen el cronòmetre a un altre camp lliure |

## Estats del model

`Tournament` guanya `pending: FieldTimer?` (D-15) i `TimersUiState.selectedField` passa a ser
`Int?` (`null` = cap camp triat). Un camp «ocupat» és el que té un cronòmetre en marxa o temps
desat; «lliure» és la resta. La resta de la jornada (compte enrere, xiulet, servei, tema, nombre de
camps) no canvia.

## Fora d'abast (per a una altra iteració)

- Esborrar un cronòmetre sol: només hi ha el reinici de jornada (dins de Configuració, D-16).
- Descartar un cronòmetre acabat de crear sense assignar-lo (ara mateix cal assignar-lo i reiniciar).
- Noms de camp (D-02 els preveu, però encara no s'implementen).
