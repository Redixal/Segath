# Configurar Firebase para Segath

Sigue los pasos en orden. El paso 5 (descargar `google-services.json`) debe ir **después** de los pasos 2 y 4.

## 1. Crear el proyecto

1. Entra a https://console.firebase.google.com con tu cuenta de Google.
2. "Crear un proyecto" → nombre `segath` → puedes desactivar Google Analytics → "Crear proyecto".

## 2. Activar Authentication

1. Menú "Compilación" → "Authentication" → "Comenzar".
2. Pestaña "Sign-in method":
   - Activa **Correo electrónico/contraseña** (solo la primera opción) → Guardar.
   - Activa **Google** → elige un correo de asistencia → Guardar.

## 3. Crear la Realtime Database

1. "Compilación" → "Realtime Database" → "Crear base de datos".
2. Elige la ubicación más cercana (si ofrece `us-central1`, sirve) y el modo **bloqueado**.
3. Pestaña "Reglas": borra todo, pega el contenido de `database.rules.json` (en la raíz del proyecto) y pulsa "Publicar".
4. Copia la **URL de la base** que aparece arriba en la pestaña "Datos" (algo como `https://segath-xxxx-default-rtdb.firebaseio.com`). La necesitas para el Wemos.

## 4. Registrar la app Android

1. Rueda de ajustes → "Configuración del proyecto" → "Tus apps" → ícono de Android.
2. Nombre del paquete: `com.example.segath`. Apodo: `Segath`.
3. SHA-1 de depuración (necesario para Google): en Android Studio abre la terminal del proyecto y ejecuta `./gradlew signingReport` (en Windows: `gradlew.bat signingReport`). Copia el valor `SHA1` de la variante `debug` y pégalo en el campo de certificado SHA-1.
4. "Registrar app".

## 5. Descargar `google-services.json`

1. Pulsa "Descargar google-services.json".
2. Cópialo dentro de la carpeta `app/` del proyecto: `C:\GITHUB\Segath\app\google-services.json`.
3. Si activaste Google o agregaste el SHA-1 después de descargar, vuelve a descargar el archivo y reemplázalo.

## 6. Crear la cuenta del Wemos

1. Authentication → pestaña "Users" → "Agregar usuario".
2. Correo: `wemos-segath-01@segath.app` (si usas otro ID de módulo, el correo es `wemos-<ID>@segath.app`).
3. Contraseña: una que solo tú sepas (mínimo 6 caracteres). Anótala para el sketch.

## 7. Cargar el sketch en el Wemos

1. En Arduino IDE instala la librería "Firebase Arduino Client Library for ESP8266 and ESP32" (autor Mobizt) y el soporte de placas ESP8266.
2. Abre `docs/wemos/segath_wemos.ino` y rellena las constantes del inicio: WiFi, `API_KEY` (Configuración del proyecto → General → "Clave de API web"), `DATABASE_URL`, `DEVICE_ID`, `PAIRING_CODE` (6 o más caracteres, sin espacios), y correo/contraseña del paso 6.
3. La función `readTemperatureC()` es temporal: devuelve `NAN` y no sube datos hasta que la cambies según el sensor que tengas.

## 8. Vincular el módulo en la app

En Monitoreo, escribe el `DEVICE_ID` y el `PAIRING_CODE` del sketch. Solo vincula si el Wemos ya arrancó y escribió su código al menos una vez.

## 9. Pruebas manuales de las reglas (Rules Playground)

En Realtime Database → Reglas → "Rules Playground":

- Usuario vinculado lee `devices/segath-01/latest`: permitido.
- Otro usuario autenticado lee `devices/segath-01/latest`: denegado.
- Usuario escribe `users/<su uid>/link` con código incorrecto: denegado.
- Usuario escribe `devices/segath-01/latest`: denegado (solo el Wemos).

## 10. Probar sin hardware

Antes de conectar el Wemos puedes escribir a mano en la consola `devices/segath-01/pairingCode` = `abc123` y `devices/segath-01/latest` = `{ "gasPpm": 120, "temperatureC": 27, "ts": <milisegundos actuales> }`, y vincular desde la app con ese ID y código. Para ver cambios en vivo, edita `gasPpm` en la consola.
