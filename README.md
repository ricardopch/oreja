# Oreja – medidor de decibelios para tablet

Pantalla completa, fondo negro, oreja gigante que cambia de color según el ruido
(verde / amarillo / rojo) y, debajo, el valor en dB.

- **Ruidos breves:** la medida se hace en bloques muy cortos (20 ms por defecto) y la pantalla
  muestra el bloque más alto de cada intervalo. Además, tras un ruido fuerte la cifra y el color
  se mantienen 2 s ("retención de picos") para que dé tiempo a verlo.
- **Gráfico:** tocando la pantalla se abre el historial. *Por hora* (últimas 24 h) y *Por día*
  (últimos 30 días). Cada barra es el nivel medio del periodo y la raya blanca el máximo.
- **Ajustes dentro de la app:** en el gráfico, botón **Ajustes**. Se pueden cambiar los niveles
  de color, la calibración, la frecuencia de muestreo, la entrada de micrófono, el tiempo de
  respuesta, la retención de picos, la actualización de pantalla, los días de historial,
  el cierre automático del gráfico y el arranque automático.

## Cómo obtener la APK
1. Sube este proyecto a un repositorio de GitHub (rama `main`), arrastrando las carpetas
   enteras para que conserven su estructura.
2. GitHub compila solo: pestaña **Actions → Compilar APK**.
3. La APK queda en **Releases → "APK más reciente"** y también como artefacto `oreja-apk`.

## Instalar en la tablet
- Permitir "instalar apps desconocidas" para el navegador, descargar `app-debug.apk` e instalar.
- Abrir una vez y **conceder el permiso de micrófono**.

## Consejos para dejarla fija
- Pantalla siempre encendida mientras está enchufada (la app ya impide que se apague).
- Desactivar el ahorro de batería / optimización para esta app.
- Las cifras son orientativas: calibra con un sonómetro de referencia (Ajustes → Calibración).
