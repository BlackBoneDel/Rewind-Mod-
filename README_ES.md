# RewindAnything

**[Descargar v0.0.1-alpha](https://github.com/BlackBoneDel/Rewind-Mod-/releases/tag/v0.0.1-alpha)** —
jar del mod para Fabric `1.21.11` (incluye `:core`/`:api`/zstd vía
jar-in-jar; loader >= 0.20.1).

**Grabación de pantalla estilo OBS + editor estilo Lunar, dentro de Minecraft.**
Mod de Fabric solo para el cliente en **Minecraft 1.21.11** — graba toda la
pantalla (menús, otras ventanas, tu escritorio) y además una capa de escena
opcional del mundo, luego edita con una línea de tiempo real: rampas de
velocidad, keyframes, cajas de desenfoque, reencuadre vertical y marcadores
de eventos locales.

## Características

- **Modos SCREEN_ONLY y SCREEN_PLUS_SCENE.** La capa de escena se activa
  solo con veredicto GO del PoC, servidor no excluido y Safe Mode apagado
  (INV-09).
- **Shadow Rewind (opcional, apagado por defecto).** Buffer rodante de
  10 minutos en segmentos de 2 s; F10 guarda el último momento. Zstd, tope
  de disco, limpieza FIFO con pines.
- **Pipeline FFmpeg grado OBS.** Detección NVENC/AMF/QSV/VideoToolbox,
  canales LGPL/GPL, color bt709/tv, pacing CFR con relleno de duplicados.
  FFmpeg **nunca va incluido** (INV-05): descarga firmada (Ed25519) o tu
  propia instalación.
- **Editor.** Undo de 200 pasos, miniaturas de forma de onda, debounce de
  seek, anillo de fotogramas decodificados, export 720p→4K y 9:16.
- **Anti-cheat seguro por diseño.** Cero intercepción de paquetes, cero
  freecam en multiplayer en vivo; verificado con ArchUnit + escáner de
  fuentes en cada corrida (INV-01, INV-02).
- **Diagnósticos honestos.** Logs anonimizados (rutas, IPs, servidores),
  rate limiting, WAL de recuperación tolerante a colas 0x00, Safe Mode.

## Seguro para Anti-Cheat

RewindAnything nunca lee ni intercepta tráfico de red. El grafo de módulos
se verifica en CI: nada de `io.netty`, nada de `net.minecraft.network` — y
`:vulkan-bridge` además nunca toca OpenGL. Las cámaras de reproducción
offline requieren un token de capacidad que **no puede** existir conectado
a un servidor remoto. Los servidores competitivos se pueden excluir por
dominio y la capa de escena degrada a SCREEN_ONLY.

## Licencias

| Componente | Licencia |
| :-- | :-- |
| Código RewindAnything | **MIT** |
| FFmpeg (provisto por el usuario, nunca incluido) | LGPL-2.1 o GPLv3 |
| OpenH264 | BSD-2 de Cisco + notas de patentes |
| Fuentes del editor | **SIL OFL 1.1** |

## Transparencia de IA

Desarrollado con asistencia de IA bajo dirección humana — divulgación
completa en [`docs/AI_DISCLOSURE.md`](docs/AI_DISCLOSURE.md). Todo el arte
es hecho por humanos; no se envían imágenes generadas por IA.

## Instalación

1. Instala **Fabric Loader >= 0.20.1** para Minecraft **1.21.11**.
2. Copia el jar del mod a `mods/`.
3. Ten FFmpeg en el `PATH`, o deja que el mod descargue una compilación
   firmada en el primer uso.
4. Teclas: **Shift+R** grabar, **F10** guardar clip de sombra,
   **Ctrl+Shift+E** editor (todas configurables).

## Documentación

- [`docs/API_GUIDE.md`](docs/API_GUIDE.md)
- [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md)
- [`docs/compat_notes.md`](docs/compat_notes.md)
- [`docs/porting_guide_26_1.md`](docs/porting_guide_26_1.md)

English: [`README.md`](README.md)

