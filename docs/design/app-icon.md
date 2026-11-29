# Icona de l'app — «A · Añadido»

Referència: `docs/design/reference/a-anadido-html.zip` (mockup de disseny exportat; el
runtime React del zip no forma part del codi de l'app).

## Concepte

Cronòmetre amb l'agulla apuntant al «+»: el temps que s'afegeix al partit.

## Colors

| Rol | Valor |
|---|---|
| Fons (navy) | `#0F1A2B` |
| Accent (esfera i corona) | `#3B82F6` |
| Tinta (agulla i creu) | `#F8FAFD` |

Variants del mockup (no implementades): tema fosc `#1B2433` + traç `#A9C4F5`, tema clar
`#DCE6F7` + traç `#1E3A6E`.

## Fitxers Android

- `res/drawable/ic_launcher_background.xml` — fons navy.
- `res/drawable/ic_launcher_foreground.xml` — marca sobre el fons adaptatiu (108 dp).
- `res/drawable/ic_launcher_monochrome.xml` — capa monocroma (icones temàtiques Android 13+).
- `res/drawable/ic_app_icon.xml` — la mateixa icona amb cantonades arrodonides, per a la
  capçalera de l'app.
- `res/mipmap-anydpi-v26/ic_launcher*.xml` — adaptive icon amb les tres capes.

La marca es dibuixa amb el mateix traç (9 unitats sobre el viewBox 72 del mockup, escalat)
i es manté dins la zona segura de l'adaptive icon.
