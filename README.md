# Sudoku para Android

Juego de Sudoku para Android escrito en Java puro, sin librerías externas.

## 📲 Descargar

**[Descargar Sudoku.apk](https://github.com/pedro2213195743-del/sudoku-android/releases/latest/download/Sudoku.apk)**

Abre el enlace desde el móvil, instala el archivo y acepta "Permitir instalar apps de origen desconocido" si Android lo pide. Requiere Android 5.0 o superior.

## Funciones

- 4 dificultades: Fácil, Medio, Difícil y Experto (cada sudoku tiene solución única)
- Resaltado de fila, columna, bloque y números iguales; errores en rojo
- Deshacer, Borrar, Notas (candidatos) y Pistas
- Contador de números restantes, cronómetro, errores y mejor tiempo por dificultad
- Guardado automático de la partida

## Compilar

Necesita JDK y el Android SDK (build-tools 35, platform android-35):

```bash
./build.sh
```

Genera `Sudoku.apk` usando aapt2, javac, d8, zipalign y apksigner (sin Gradle).
