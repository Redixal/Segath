# Segath: conexión a Firebase, rediseño del frontend y limpieza de lo de prueba

Fecha: 2026-11-25 · Estado: borrador para aprobación

## Intención

Segath es una app Android (Kotlin + Jetpack Compose) que muestra gas y temperatura de un módulo Wemos (ESP8266). Hoy la app no tiene backend: el login acepta cualquier dato, los sensores son números aleatorios, hay alertas precargadas y botones "Simular (Dev)". El usuario quiere que funcione de verdad:

- El Wemos envía gas y temperatura a Firebase.
- Firebase entrega esos datos a la app.
- Todo en la app se maneja con Kotlin y Android Studio.
- Se mejora el frontend, se elimina todo lo de prueba y, si no hay datos, la app muestra un estado neutro.

## Objetivos

1. Login real (correo/contraseña y Google) y recuperación de contraseña real, con Firebase Auth.
2. Lecturas en vivo desde Firebase Realtime Database.
3. Alertas reales, generadas a partir de las lecturas y guardadas en la base de datos.
4. Ajustes de perfil que se guardan por usuario.
5. Cero datos falsos: sin dato, la app muestra "--" y un mensaje claro.
6. Interfaz renovada y consistente en modo claro y oscuro.
7. Reglas de seguridad de la base y un programa de ejemplo para el Wemos.

## No objetivos

- Notificaciones con la app cerrada (requiere Cloud Functions + FCM, plan Blaze). La estructura queda lista para sumarlo después.
- Inicio de sesión con Apple, alertas por correo y varios módulos por usuario.
- Calibración precisa del MQ-2 a ppm. El valor es aproximado.
- Versión iOS.

## Anti-objetivos (fallaría aunque compile)

- Mostrar un número inventado cuando no hay conexión.
- Que un usuario pueda leer el módulo de otro.
- Dejar botones o textos que finjan funciones que no existen.

## Restricciones

- El proyecto `C:\GITHUB\Segath` usa Compose, Material 3, minSdk 24 y una sola carpeta `app`.
- El proyecto de Firebase lo crea el usuario con su cuenta de Google y entrega `google-services.json`. Sin ese archivo la app no compila con Firebase.
- El Wemos se programa en Arduino C++. No existe Kotlin para él.
- No puedo compilar ni probar en un teléfono desde aquí. El usuario compila en Android Studio.

## Enfoques considerados

- **A. Realtime Database + Auth (elegido).** Liviano para el ESP8266, actualización instantánea, costo mínimo. Límite: las alertas se generan dentro de la app.
- **B. Firestore + Auth.** Consultas más ricas, pero librería pesada y poco estable en ESP8266, y cada actualización cuenta como lectura.
- **C. A + Cloud Functions + FCM.** Alertas con la app cerrada. Pide plan Blaze (tarjeta). Se deja como evolución.

## Diseño

### Modelo de datos (Realtime Database)

```
devices/{deviceId}/latest   { gasPpm, temperatureC, ts }       ← el Wemos sobrescribe cada ~5 s
devices/{deviceId}/readings/{pushId} { gasPpm, temperatureC, ts } ← historial, ~1 por minuto
users/{uid}/deviceId        "segath-01"                         ← módulo vinculado
users/{uid}/settings        { push, highTemp, celsius, dark }
users/{uid}/alerts/{id}     { title, description, severity, type, ts, read }
```

`ts` lo pone el servidor (`{".sv":"timestamp"}`), porque el ESP8266 no tiene reloj.

### Reglas de seguridad

- `devices/$id`: lectura solo si `users/{auth.uid}/deviceId == $id`.
- Escritura solo desde la cuenta del Wemos, que es un usuario de Firebase Auth propio (por ejemplo `wemos-segath-01@segath.app`).
- `users/$uid`: lectura y escritura solo del propio usuario.

Se entrega como `database.rules.json`.

### App (Kotlin)

- Capas: `data/` (AuthRepository, DeviceRepository con `callbackFlow` sobre la base, SettingsRepository), `ui/` (pantallas + ViewModels con `StateFlow`), `domain/` (clasificador de umbrales).
- Dependencias nuevas: Firebase BoM (Auth, Realtime Database), plugin `google-services`, Credential Manager + Google ID, lifecycle-viewmodel-compose. Versiones se verifican al implementar.
- Sesión persistente: si ya hay usuario, se salta splash/onboarding/login. El onboarding se muestra solo la primera vez.
- Umbrales (los que ya usa la app): gas > 200 ppm advertencia, > 300 crítico; temperatura > 33 °C precaución, > 38 °C crítica.
- Alertas: se crean cuando el estado pasa de normal a advertencia/crítico (no en cada lectura) y se guardan en `users/{uid}/alerts`. Si la app está abierta y el ajuste lo permite, también sale la notificación del sistema.

### Estados de la pantalla de monitoreo

| Situación | Qué se ve |
|---|---|
| Cargando | Indicador de carga |
| Sin módulo vinculado | Pantalla para ingresar el ID del módulo |
| Vinculado, sin datos | "--" en ambos sensores y "Sin datos del módulo" |
| Última lectura con más de 2 min | Último valor atenuado y "Sin conexión · hace X min" |
| Normal | Valores y estado en verde |
| Advertencia o crítico | Valores y estado en naranja o rojo |

### Frontend renovado

- Tarjeta principal de estado ("Todo en orden" / "Precaución" / "Peligro") con indicador de conexión.
- Tarjetas de sensor con medidor y mini gráfico de las últimas lecturas (dibujado con Canvas, sin librerías).
- Alertas: lista con tiempo relativo, marcar como leída y limpiar.
- Perfil: sección de módulo vinculado (ver ID, desvincular), ajustes guardados de verdad.
- Pantallas de login/registro/recuperación pasan a usar el tema de la app (hoy tienen colores fijos que ignoran el modo claro).

### Lo que se elimina

- Botones "Simular (Dev)" y "Restablecer", valores aleatorios, alertas precargadas, "Crear alerta de prueba".
- Botón Apple y el login simulado de Google. Se reemplaza por Google real.
- "Alertas por correo" (con A no se pueden enviar) y las filas de Términos y Privacidad (no tienen contenido).
- Texto "Simulación en Tiempo Real (Placeholder)" y el campo `photoresistorValue` (el Wemos solo envía gas y temperatura).

### Entregables adicionales

- `database.rules.json`
- `docs/wemos/segath_wemos.ino`: programa de ejemplo que inicia sesión como usuario del módulo y escribe `latest` y `readings`.
- `docs/firebase-setup.md`: pasos para crear el proyecto, activar Auth y la base, registrar la app y descargar `google-services.json`.

## Decisiones mías (revisables)

- Se elimina el modo invitado: con reglas por usuario no hay datos que mostrarle sin cuenta.
- Vinculación del módulo escribiendo su ID en la app.
- Umbrales fijos en el código, no configurables por el usuario.
- El programa del Wemos asume el sensor de temperatura que el usuario indique; hasta entonces la lectura queda aislada en una función para cambiarla.

## Ajustes hechos al planificar

- **Vinculación con ID + código.** Con solo el ID, cualquiera que lo adivine leería los datos de otro módulo (anti-objetivo). El Wemos escribe `devices/{id}/pairingCode` al arrancar y las reglas solo aceptan `users/{uid}/link {deviceId, code}` si el código coincide. `users/{uid}/link` reemplaza a `users/{uid}/deviceId`.
- **Modo oscuro se guarda en el teléfono**, no en Firebase, para que login y onboarding respeten el tema. El resto de ajustes sigue en `users/{uid}/settings`.
- **La primera lectura al abrir la app no crea alerta** (solo fija la línea base). El peligro se ve en la tarjeta principal. Tampoco crean alertas las lecturas "sin conexión".
- **Se elimina `AlertType.SYSTEM`**; quedan gas y temperatura.
- Si la temperatura del Wemos aún no está configurada, el programa no sube datos (no manda valores falsos).

## Queda para quien construya

- Versiones exactas de Firebase y Credential Manager.
- Detalles visuales finos (espaciados, animaciones).
- Estructura interna de los ViewModels.

## Verificación

- Pruebas unitarias del clasificador de umbrales y de la regla de "sin conexión".
- Compilación en Android Studio y prueba con datos escritos a mano en la consola de Firebase, antes de conectar el Wemos.
