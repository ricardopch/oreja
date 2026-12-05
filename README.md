# Oreja – medidor de decibelios para tablet

Pantalla completa, fondo negro, oreja gigante que cambia de color según el ruido
(verde / amarillo / rojo) y, debajo, el valor en dB. Se actualiza cuatro veces por segundo.

**Gráfico:** tocando la pantalla se abre el historial. Botones *Por hora* (últimas 24 h) y
*Por día* (últimos 30 días). Cada barra es el nivel medio del periodo y la raya blanca el máximo.
Vuelve sola a la oreja tras 1 minuto sin tocar. Los datos se guardan en la propia tablet
(un registro por minuto, 60 días de historial).

## Cómo obtener la APK
1. Sube este proyecto al repositorio (rama `main`).
2. GitHub compila solo: pestaña **Actions → Compilar APK**.
3. La APK queda en **Releases → "APK más reciente"** (descarga directa desde la tablet)
   y también como artefacto `oreja-apk` dentro de la ejecución.

## Instalar en la tablet
- Ajustes → permitir "orígenes desconocidos" / instalar apps desconocidas para el navegador.
- Descargar `app-debug.apk` e instalar.
- Abrir una vez y **conceder el permiso de micrófono**. Desde entonces arranca sola al encender.

## Ajustes
En `app/src/main/java/com/oreja/decibelios/Config.kt`:
- `YELLOW_FROM_DB` / `RED_FROM_DB`: umbrales de color (por defecto 60 y 80).
- `CALIBRATION_OFFSET_DB`: calibración (por defecto 90). Ajústalo comparando con un sonómetro de referencia.
- `RETENTION_DAYS`: días de historial (por defecto 60).

## Consejos para dejarla fija
- Pantalla: poner "tiempo de espera" al máximo o "siempre activa" al estar enchufada
  (la app ya impide que se apague la pantalla mientras está abierta).
- Desactivar el ahorro de batería / optimización para esta app.
- Al ser tablet antigua, el micrófono puede aplicar control automático de ganancia: las cifras son orientativas.
