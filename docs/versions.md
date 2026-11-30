# Versions

Cada versió publicada es marca amb una **etiqueta anotada** de git (`vX.Y.Z`) sobre `main`.
L'etiqueta és el punt de referència: el codi d'aquell moment queda congelat i sempre es pot
recuperar, encara que `main` continuï avançant.

`versionName` a `app/build.gradle.kts` ha de coincidir amb l'etiqueta; `versionCode` és un
enter que només puja (necessari per instal·lar per sobre d'una versió anterior).

## Com recuperar una versió

```bash
git tag -l                        # llista les versions disponibles
git switch -c meva-copia v1.0.0   # branca de treball a partir de la 1.0.0
# o, només per mirar-la sense tocar res:
git switch --detach v1.0.0
```

Si ja esteu en una altra branca i voleu tornar enrere del tot (`git reset --hard v1.0.0`),
feu abans una branca de seguretat: `git branch abans-de-tornar-enrere`.

Construir l'APK d'una versió antiga: `git switch -c v1.0.0-copia v1.0.0 && ./gradlew :app:assembleDebug`.

## Registre

| Versió | Data | Etiqueta | Contingut |
|---|---|---|---|
| **2.0.0** | 2026-11-30 | `v2.0.0` (branca `feature/v2.0.0`) | Cronòmetre que **es crea** i s'assigna a un camp: icona gran de crear, «Inicia» manual, fletxes que només passen per camps lliures, «Reprèn» des de la llista i fletxes que mouen el crono per corregir el número (D-10…D-15). Reinici de jornada a Configuració (D-16) i «Eliminar tots els cronos» al compte enrere (D-17). `versionCode` 2. |
| **1.0.0** | 2026-11-30 | `v1.0.0` | MVP complet: camp actual amb fletxes, cronòmetre d'extra amb play/pausa, configuració de camps (nom, −/+, paperera, afegir), final de jornada amb compte enrere simultani ordenat per final, xiulet amb volum multimèdia, pantalla sempre encesa i servei en primer pla (D-05). Tema Sistema/Clar/Fosc. `D-01`…`D-09`. |

## Properes versions

- Canvieu `versionCode` (+1) i `versionName` a `app/build.gradle.kts`.
- Actualitzeu la taula d'aquest fitxer.
- `git commit -am "Versió X.Y.Z" && git tag -a vX.Y.Z -m "Versió X.Y.Z"`.

## Còpies de seguretat

Cada versió tancada es desa també com a **APK signat** fora del repositori, en una carpeta germana
del projecte: `extra-timers-releases/<versió>/extra-timers-<versió>.apk`. Així la 1.0.0 és
instal·lable sense haver de reconstruir res. Al costat hi ha també `extra-timers.git.bundle`
(`git bundle create … --all`), que permet reconstruir el repositori sencer amb les etiquetes
(`git clone extra-timers.git.bundle`) si es perd la carpeta del projecte.

El repositori no té remot: les etiquetes viuen només en aquesta màquina. Si es vol una còpia
fora del disc local, `git bundle create ../extra-timers.bundle --all` o pugeu el repo a un remot
privat.
