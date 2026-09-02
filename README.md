# CleanForge

**Limpieza de disco rápida, inteligente y sin sorpresas.**

![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)
![Java](https://img.shields.io/badge/Java-21%2B-orange)
![JavaFX](https://img.shields.io/badge/JavaFX-21-blue)
![Platform](https://img.shields.io/badge/platform-Windows%20%7C%20macOS%20%7C%20Linux-lightgrey)
![Status](https://img.shields.io/badge/status-V1%20verificada%20en%20Windows-brightgreen)

## ¿Qué es CleanForge?

CleanForge es una aplicación de escritorio multiplataforma que hace dos cosas: libera espacio desperdiciado — archivos temporales, programas que ya no usás, duplicados, archivos grandes olvidados — y te ayuda a mantener tus archivos organizados, sugiriendo cómo acomodarlos por tipo, proyecto o antigüedad. Todo basado en cómo usás realmente tu equipo, no en reglas genéricas.

Pensado desde cero para tres cosas: **interfaz moderna**, **funcionamiento rápido e intuitivo**, y **margen de error mínimo** — nunca vas a perder un archivo por accidente.

## Funcionalidades

- 🗑️ **Archivos temporales y caché** — detecta archivos de sistema y de navegadores en las rutas correctas de cada SO
- 📦 **Programas viejos o no usados** — analiza la última fecha de uso real: Registro en Windows, metadata en macOS. En Linux enumera lo instalado con `dpkg`/`rpm`, pero esos gestores no exponen fecha de último uso, así que ahí no se sugiere nada todavía (ver limitaciones)
- 🔁 **Duplicados** — detección por hash, optimizada para no escanear el disco entero innecesariamente
- 📁 **Archivos grandes olvidados** — cruza tamaño con antigüedad de acceso
- 🧠 **Sugerencias inteligentes** — sistema de scoring que prioriza qué borrar primero según impacto real, incluyendo instaladores de programas que ya se instalaron
- 🗂️ **Organización de archivos** — sugiere cómo reordenar carpetas como Escritorio, Descargas y Documentos: por tipo de archivo, por proyecto (agrupando versiones relacionadas) o por antigüedad — vos revisás el plan antes de mover nada

## Capturas

_Próximamente — la UI ya está terminada con el sistema de diseño aplicado; faltan subir las capturas._

## Por qué CleanForge

| | |
|---|---|
| **Moderno** | UI en JavaFX con CSS custom, sin el look genérico de Java de escritorio |
| **Rápido** | Escaneo corre en background, la interfaz nunca se traba |
| **Inteligente** | No es "borrar todo lo temporal" — prioriza por uso real, con scoring |
| **Seguro** | Papelera del sistema en vez de borrado permanente, confirmación explícita siempre, lista de exclusión de rutas críticas, modo dry-run por defecto |
| **Organizado** | No solo libera espacio — te ayuda a mantener orden real en tus carpetas |

## Stack técnico

- Java 21+ / JavaFX 21
- Maven (proyecto multi-módulo)
- jlink (runtime custom) + jpackage (instaladores nativos por SO)

## Estructura del proyecto

```
cleanforge/
├── core/               # lógica pura, sin dependencias de UI (módulo JPMS cleanforge.core)
│   ├── scanners/       # TempFileScanner, DuplicateScanner, OldProgramScanner, LargeFileScanner
│   ├── organizer/      # OrganizationAdvisor — clasifica y sugiere reordenamiento de archivos
│   ├── scoring/        # ScoringEngine — prioridad 0-100, y los nombres de categoría compartidos
│   ├── safety/         # ExclusionList + TrashService — la capa que evita accidentes
│   ├── platform/       # implementaciones específicas por SO
│   ├── model/          # ScanResult, DetectedItem, OrganizationSuggestion (records inmutables)
│   └── config/         # ScanConfig
├── ui/                 # JavaFX programático, sin FXML (módulo JPMS cleanforge.ui)
│   ├── views/          # Dashboard, Limpieza, Organización, Reportes, Ajustes
│   ├── viewmodel/      # DashboardModel — capa observable sobre los records del core
│   ├── components/     # tarjetas de métrica, barras, filas seleccionables
│   ├── theme/          # Tokens, HeatScale, Fonts
│   └── resources/      # cleanforge.css + tipografías empaquetadas
└── packaging/          # scripts jlink/jpackage por SO
```

`ui` depende de `core`; `core` no sabe que la UI existe.

## Requisitos de desarrollo

- **JDK 21+** — probado con JDK 24; el proyecto fija `maven.compiler.release=21`, así que compila en el nivel de lenguaje correcto sin importar qué JDK más nuevo tengas instalado
- **Maven — no hace falta instalarlo.** El proyecto se construye con el wrapper (`./mvnw`, o `.\mvnw.cmd` en Windows), que está fijado a la versión 3.9.9 y se la baja solo la primera vez. Todos los comandos de abajo lo usan: un `mvn` global no hace falta y no se asume en ningún lado
- **Para generar el instalador `.msi` en Windows: WiX Toolset v3.14.1 específicamente — no v4, v5 ni v6.** Aunque las notas de JDK 24 anuncian soporte para WiX 4/5, hay bugs abiertos y confirmados que lo rompen en la práctica ([JDK-8347024](https://bugs.openjdk.org/browse/JDK-8347024), [JDK-8356592](https://bugs.openjdk.org/browse/JDK-8356592)). Instalá la v3.14.1 desde el [release oficial en GitHub](https://github.com/wixtoolset/wix3/releases/tag/wix3141rtm) — no la versión "última" de wixtoolset.org, que hoy es v5/v6 y no te va a servir para `jpackage`.

## Instalación

### Usuarios

Descargá el instalador correspondiente a tu sistema desde la sección [Releases](../../releases) (`.msi`/`.exe` Windows, `.dmg` macOS, `.deb`/`.rpm` Linux).

### Desarrollo

```bash
git clone https://github.com/Nyyko990/cleanforge.git
cd cleanforge
./mvnw clean install      # compila los dos módulos y corre los 57 tests
./mvnw javafx:run -pl ui  # levanta la app desde el código fuente
```

En Windows es lo mismo con `.\mvnw.cmd` en lugar de `./mvnw`.

### Generar el instalador

```bash
powershell ./packaging/windows.ps1   # .msi -> dist/   (necesita WiX 3.14.1)
./packaging/unix.sh                  # .dmg / .deb / .rpm, corriendo EN ese sistema
```

Los dos scripts hacen el build completo por su cuenta: `jlink` arma un runtime propio con
solo los módulos que la app usa (~90 MB) y `jpackage` lo envuelve en el instalador nativo.
`jpackage` no cross-compila — cada instalador tiene que generarse en su propio sistema.

## Estado del proyecto

✅ **Versión 1 construida, empaquetada y verificada en Windows** — 57/57 tests pasando (48 en `core`, 9 en `ui`), instalador `.msi` real generado con WiX 3.14.1, instalado y ejecutado desde el paquete.

Incluye el sistema de diseño propio aplicado a toda la interfaz: paleta cálida sobre fondo oscuro, tipografías Inter + JetBrains Mono empaquetadas dentro del instalador (no dependen de las fuentes del sistema), y una **escala de calor** de tres niveles que colorea prioridades, severidad por tamaño y avisos según qué tan urgente es cada cosa. El dashboard se alimenta de datos reales y se actualiza solo cuando termina un escaneo o cuando borrás u organizás archivos, sin reiniciar.

CleanForge se desarrolla por versiones completas y funcionales, no por fases parciales — cada versión es una entrega usable de principio a fin.

**Limitaciones conocidas de esta V1:**
- El código específico de macOS y Linux está escrito según spec pero no ejecutado todavía — no hay máquina disponible para probarlo
- En Linux, la detección de programas viejos no genera sugerencias por ahora: `dpkg`/`rpm` no exponen fecha de último uso, y el scanner prefiere no sugerir nada antes que arriesgar una sugerencia incorrecta — pendiente de revisión en una futura versión
- El "espacio liberado" se cuenta por sesión: todavía no hay historial que sobreviva a cerrar la app
- El dashboard reacciona a lo que hacés dentro de CleanForge, pero no vigila el disco en segundo plano: si borrás algo desde el Explorador, hace falta volver a escanear

## Seguridad

CleanForge nunca borra nada de forma permanente por defecto:

- Todo borrado usa la papelera del sistema (`Desktop.getDesktop().moveToTrash()`)
- Confirmación explícita antes de cualquier acción, con resumen de qué se va a borrar
- Lista de exclusión hardcodeada de rutas críticas del sistema
- Modo dry-run activado por defecto hasta que el usuario confirme modo activo

## Licencia

Este proyecto está bajo licencia MIT — ver [LICENSE](LICENSE) para más detalles.
