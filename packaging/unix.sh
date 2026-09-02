#!/usr/bin/env bash
# Genera el instalador nativo en macOS (.dmg) o Linux (.deb / .rpm).
#
# jpackage NO cross-compila: cada instalador se arma corriendo este script
# en el sistema correspondiente. En Windows usar packaging/windows.ps1.
#
# Uso:  ./packaging/unix.sh

set -euo pipefail

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUNTIME="$RAIZ/ui/target/cleanforge-runtime"
SALIDA="$RAIZ/dist"
VERSION="1.0.0"

# el tipo de paquete depende del SO donde corremos
case "$(uname -s)" in
    Darwin) TIPO="dmg" ;;
    Linux)
        if command -v dpkg >/dev/null 2>&1; then TIPO="deb"; else TIPO="rpm"; fi
        ;;
    *)
        echo "Sistema no soportado por este script. En Windows usar packaging/windows.ps1" >&2
        exit 1
        ;;
esac

echo "==> Compilando y generando runtime con jlink"
cd "$RAIZ"
rm -rf "$RUNTIME"
"$RAIZ/mvnw" clean install -DskipTests
"$RAIZ/mvnw" -pl ui javafx:jlink

[ -d "$RUNTIME" ] || { echo "no se genero el runtime en $RUNTIME" >&2; exit 1; }

echo "==> Generando instalador .$TIPO con jpackage"
mkdir -p "$SALIDA"

jpackage \
    --type "$TIPO" \
    --name CleanForge \
    --app-version "$VERSION" \
    --vendor CleanForge \
    --description "Limpieza de disco rapida, inteligente y sin sorpresas" \
    --runtime-image "$RUNTIME" \
    --module cleanforge.ui/com.cleanforge.ui.CleanForgeApp \
    --java-options "--enable-native-access=javafx.graphics" \
    --dest "$SALIDA"

echo
echo "Listo. Instalador en: $SALIDA"
