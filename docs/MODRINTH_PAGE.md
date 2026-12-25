# Modrinth page — draft for v0.0.1-alpha+

> Store-page draft required by the plan's release checklist. Ready to paste
> into the Modrinth project form; keep the ES/EN parity when editing.

## Title

**RewindAnything** — OBS-style recording + timeline editor for Fabric

## Summary (EN)

OBS-style screen recording and a Lunar-style clip editor for Minecraft
(Fabric, client-side only). Shift+R to record, F10 to save the last seconds
as a clip, Ctrl+Shift+E to open the editor. No network packets, no server
install, anti-cheat friendly by design.

## Summary (ES)

Grabación de pantalla estilo OBS y un editor de clips estilo Lunar para
Minecraft (Fabric, solo cliente). Shift+R graba, F10 guarda los últimos
segundos como clip, Ctrl+Shift+E abre el editor. Sin paquetes de red, sin
instalación en el servidor, compatible con anti-cheats por diseño.

## Body (EN)

### What it does

* **Manual recording** — start/stop like OBS (`Shift+R`), pause
  (`Shift+P`), CFR output with per-resolution storage estimates shown up
  front.
* **Shadow Rewind (optional, OFF by default)** — keeps a bounded
  background buffer so `F10` instantly saves the last N seconds.
* **Gallery & editor** (`Ctrl+Shift+E`) — markers (`M`), variable-speed
  scrubbing, keyframes, undo/redo, WCAG-validated themes including
  colorblind palettes.
* **Exports** through FFmpeg with hardware encoding when available and
  automatic CPU fallback — a failed GPU job is never lost.

### Privacy & fair play

* Client-only: no network packets, nothing is sent anywhere.
* Pre-capture privacy options: hide player names, private chat and the
  scoreboard.
* Scene capture (offline free camera) is OFF by default and refuses to
  engage in live multiplayer.
* Logs are anonymized (paths, IPs) before touching disk.

### Requirements

* Minecraft **1.21.11**, Fabric Loader ≥ 0.20.1, Fabric API.
* Java 21+.
* FFmpeg on `PATH` — or let the mod fetch a **signed LGPL build** on first
  use (explicit consent wizard; GPLv3 build optional; never any nonfree
  build).

### Links

* Source & issues: https://github.com/BlackBoneDel/Rewind-Mod-
* License: MIT.

## Body (ES)

### Qué hace

* **Grabación manual** — iniciar/detener como OBS (`Shift+R`), pausar
  (`Shift+P`), salida CFR con estimaciones de almacenamiento por
  resolución visibles desde el asistente.
* **Shadow Rewind (opcional, apagado por defecto)** — mantiene un búfer
  limitado en segundo plano para que `F10` guarde al instante los últimos
  N segundos.
* **Galería y editor** (`Ctrl+Shift+E`) — marcadores (`M`), scrubbing a
  velocidad variable, keyframes, undo/redo, temas validados WCAG con
  paletas daltónicas.
* **Exportación** vía FFmpeg con codificación por hardware cuando está
  disponible y respaldo automático en CPU — un job de GPU que falla nunca
  se pierde.

### Privacidad y juego limpio

* Solo cliente: sin paquetes de red, nada se envía a ningún sitio.
* Opciones de privacidad pre-captura: ocultar nombres, chat privado y
  scoreboard.
* La captura de escena (cámara libre offline) está apagada por defecto y
  se niega a activarse en multijugador en vivo.
* Los logs se anonimizan (rutas, IPs) antes de escribirse a disco.

### Requisitos

* Minecraft **1.21.11**, Fabric Loader ≥ 0.20.1, Fabric API.
* Java 21+.
* FFmpeg en el `PATH` — o deja que el mod descargue una **compilación
  LGPL firmada** en el primer uso (asistente con consentimiento explícito;
  compilación GPLv3 opcional; nunca compilaciones nonfree).

### Enlaces

* Código e issues: https://github.com/BlackBoneDel/Rewind-Mod-
* Licencia: MIT.

## Metadata checklist (form fields)

| Field | Value |
| :-- | :-- |
| Project type | Mod |
| Client/Server | Client-side only |
| Categories | Utility, Decoration? → **Utility** only (no gameplay advantage) |
| Environment | `client` |
| License | MIT |
| Supported MC | 1.21.11 |
| Dependencies | Fabric API (required) |
| First gallery version | v0.0.1-alpha |
