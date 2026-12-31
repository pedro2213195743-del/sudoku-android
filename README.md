# Sudoku para Android

Juego de Sudoku para Android escrito en Java puro, sin librerías externas.

## 📲 Descargar

**[Descargar Sudoku.apk](https://github.com/pedro2213195743-del/sudoku-android/raw/main/apk/Sudoku.apk)**

Abre el enlace desde el móvil, instala el archivo y acepta "Permitir instalar apps de origen desconocido" si Android lo pide. Requiere Android 5.0 o superior.

## Funciones

- **Menú principal** para elegir dificultad: Fácil, Intermedio, Difícil y Experto
  (cada sudoku tiene solución única), con tu récord en cada nivel y botón "Continuar partida"
- Resaltado de fila, columna, bloque y números iguales; errores en rojo
- Deshacer, Borrar, Notas (candidatos) y Pistas
- Contador de números restantes, cronómetro, errores y mejor tiempo por dificultad
- Guardado automático de la partida

### Reglas (v3.0)

- 💡 **Cada pista suma +30 s** al tiempo, y ese tiempo es el que cuenta para el récord
- ❌ **Con 5 errores la partida termina**: aparece la tarjeta "Juego terminado" con opciones para
  reintentar el mismo sudoku, ver la solución o volver al menú. Al llegar a 4 errores se muestra un aviso

### Novedades v2.0 — audio y efectos

- 🎵 **Música ambiental** original en bucle continuo, con fundido de entrada
- 🔊 **11 efectos de sonido** sintetizados (cada número suena con su propia nota de escala pentatónica)
- 📳 **Vibración háptica** distinta para aciertos, errores, líneas completadas y victoria
- ✨ **Animaciones**: aparición escalonada del tablero, "pop" al colocar, temblor rojo al fallar,
  onda de luz al completar fila/columna/bloque, anillo dorado en las pistas y onda de victoria
- 🎉 **Confeti** con física al ganar
- 🏆 **Tarjeta de victoria nueva**: degradado, trofeo animado, 1-3 estrellas, insignia de récord y
  estadísticas con contador
- ↗ **Compartir** el resultado como imagen (tablero resuelto + estadísticas)
- ⚙ **Ajustes** para activar/desactivar sonido, música y vibración

Todo el audio se genera por síntesis con `make_sounds.py` (sin muestras de terceros).

## Compilar

Necesita JDK y el Android SDK (build-tools 35, platform android-35):

```bash
./build.sh
```

Genera `Sudoku.apk` usando aapt2, javac, d8, zipalign y apksigner (sin Gradle).
