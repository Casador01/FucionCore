# FusionCore

FusionCore es una aplicación de emulación para Android basada en Libretro y en el proyecto Lemuroid. Reúne una biblioteca de juegos y herramientas para ejecutarlos en dispositivos Android, con controles táctiles y compatibilidad con núcleos de emulación.

## Funciones

- Multijugador en red local (LAN), con retransmisión de controles y resincronización manual.
- Chat de voz durante las partidas multijugador.
- Instalación de núcleos personalizados y opciones para configurar su imagen.
- Administración de la biblioteca, guardados y controles.

El multijugador no usa rollback: cada dispositivo ejecuta su propia emulación y puede desincronizarse. Para reducir diferencias, todos deberían usar la misma versión del juego y el mismo núcleo; se puede solicitar una resincronización desde la partida. Para jugar fuera de la red local se necesita una VPN o configurar el acceso a la red. FusionCore no incluye juegos, ROM ni BIOS; utiliza únicamente archivos que tengas derecho a usar.

En Android móvil, desde **Ajustes → BIOS** se pueden importar archivos de firmware obtenidos de tus propios dispositivos. FusionCore valida el MD5, instala solo BIOS admitidas y distingue archivos ausentes de archivos con contenido incorrecto.

Los núcleos no tienen que venir de un único emulador: se pueden instalar por separado desde una fuente que elijas, siempre que sean núcleos Libretro compatibles con Android y con la arquitectura del dispositivo. FusionCore comprueba el formato ELF, la arquitectura y la presencia de nombres de funciones Libretro esperados, pero no puede detectar a qué consola corresponde un núcleo; comprueba esa compatibilidad antes de asignarlo. Los núcleos personalizados no exponen sus opciones internas ni admiten estados de guardado, aunque los ajustes de vídeo por sistema siguen disponibles. Comprueba la licencia del núcleo y de su proyecto de origen antes de descargarlo o redistribuirlo; que sea de código abierto no significa que todos permitan los mismos usos.

## Compilar

Se requiere Android Studio, JDK 17 y el Android SDK configurado.

1. Clona el repositorio y su submódulo: `git clone --recurse-submodules https://github.com/Casador01/FucionCore.git`.
2. Entra en la carpeta del proyecto. La configuración Gradle referencia `lemuroid-cores`, así que su código fuente también es necesario para compilar. Si el submódulo no se descargó, ejecuta `git submodule update --init --recursive`.
3. Abre el proyecto en Android Studio o ejecuta `./gradlew assembleFreeBundleDebug`. La variante `bundle` incorpora núcleos al APK; las variantes `dynamic` están pensadas para obtenerlos aparte.

El ZIP generado por GitHub no incluye el contenido del submódulo. Si descargaste el ZIP en vez de clonar el repositorio, extrae el proyecto y descarga el módulo en su carpeta raíz con `git clone --branch master https://github.com/Swordfish90/LemuroidCores lemuroid-cores`.

Para probar la aplicación, basta con compilar una variante `debug`; Android Gradle Plugin genera y usa una clave de depuración local automáticamente. Solo necesitas una clave de firma propia para crear una versión `release` que se vaya a distribuir o actualizar. En ese caso configura `RELEASE_KEYSTORE_PATH` (opcional; por defecto `release.jks`), `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD`. En GitHub Actions, añade esos valores como GitHub Secrets; el flujo actual también requiere `RELEASE_KEYSTORE` y `RELEASE_KEYSTORE_PASSPHRASE` para descifrar el archivo de clave. No guardes contraseñas ni claves privadas en el repositorio.

### Descargar una versión de prueba

GitHub Actions compila automáticamente el APK `debug` al actualizar `main`. También puedes iniciar la compilación desde **Actions → Build debug APK → Run workflow**. Cuando termine, abre la ejecución y descarga el artefacto **FusionCore-debug**. El enlace del artefacto caduca a los 14 días. Esta versión no necesita claves propias, pero se instala como una app de prueba (`com.fusioncore.debug`).

## Origen y licencia

FusionCore contiene modificaciones y componentes basados en [Lemuroid](https://github.com/Swordfish90/Lemuroid), de Swordfish90 y colaboradores. Se distribuye bajo la licencia GNU GPL v3.0; consulta `COPYING` y conserva los avisos de autoría y licencia. Los núcleos y otras dependencias pueden tener licencias propias que también deben respetarse.
