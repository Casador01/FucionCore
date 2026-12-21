# Cambios de FusionCore

Ajustes → grupo **Extras** (Multijugador, Instalar más núcleos, Editor de núcleos) y Ajustes avanzados → **Borrar caché**.

1. Instalar núcleos: `mobile/feature/settings/customcores/` (instalador GitHub/URL/archivo con validación ELF + libretro),
   registro en `lib/core/custom/`, integración en `CoresSelection`, `GameLoader`, `CoreID.CUSTOM`.
2. Borrar caché: `AdvancedSettingsScreen/ViewModel` (muestra el tamaño usado y confirma antes de borrar).
3. Editor de núcleos: `mobile/feature/settings/coreeditor/` + `SystemVideoOverrides` (filtro, HD, alineación, tamaño de pantalla,
   opciones propias del núcleo como resolución interna). Se aplica al iniciar el siguiente juego.
4. Multijugador LAN: `shared/netplay/` (sala TCP, código de invitación, relé de entradas, resincronización de estado) y
   `mobile/feature/netplay/NetplayLobbyScreen`. Los invitados abren el juego automáticamente.
5. Chat y micrófono: `NetplayOverlay` (botones dentro de la partida) y `VoiceChat` (PCM 16 kHz mono por la misma sala).

## Limitaciones conocidas
- No se pudo compilar con Android SDK en este entorno: compila en Android Studio y corrige lo que aparezca.
  Sí se probó por separado la lógica de sala (relé, chat, estado de 3 MB, errores) y el código de invitación.
- Netplay NO es lockstep/rollback: cada dispositivo emula localmente y se reenvían botones; usa Resincronizar si se desfasan.
- Online fuera de la LAN requiere VPN (Tailscale/ZeroTier) o redirección de puertos; la sala usa la IP del dispositivo.
- Núcleos personalizados: sin estados de guardado ni opciones propias. Descargar código nativo no es válido en Google Play
  (solo versión F-Droid/GitHub).
- Interfaz de Android TV sin pantallas nuevas.

## Marca
- Nombre visible: **FusionCore** (`fusioncore_name` en `fusioncore-app/build.gradle.kts`; debug = "FusionCore Debug") y todos los textos de la app en todos los idiomas.
- Icono: adaptativo (primer plano PNG + fondo negro), redondo, legado, monocromo (iconos temáticos), banner y canal de Android TV.
- `applicationId` y paquetes: `com.fusioncore`. Se instala como app nueva (no hereda datos de instalaciones anteriores).
- Enlaces profundos: `fusioncore://`.
- Se conservan `:lemuroid-app`, `lemuroid-cores` y `lemuroid_core_*` porque los exige el repositorio externo de núcleos.

## Rendimiento
- `GamePerformanceBooster`: modo de rendimiento sostenido de Android + prioridad alta para los hilos que más CPU usan
  (emulación/render), sin depender de sus nombres. Interruptor en Ajustes avanzados ("Modo de alto rendimiento", activado).
- `android:appCategory="game"` para que Android aplique su Game Mode.
- `GameLoader.findLibrary`: ya no recorre todo `filesDir` en cada arranque; busca en ubicaciones conocidas y recuerda la ruta.
- No se activó la optimización de R8 (el proyecto trae `-dontoptimize` a propósito) ni se hizo overclock real: Android no lo permite sin root.
