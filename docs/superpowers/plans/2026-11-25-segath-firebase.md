# Segath Firebase + Frontend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que Segath lea gas y temperatura reales desde Firebase, con login real, alertas guardadas, ajustes persistentes, estado neutro sin datos y una interfaz renovada, sin nada de prueba.

**Architecture:** Capa `domain` en Kotlin puro (umbrales, alertas, formato), capa `data` con repositorios sobre Firebase Auth y Realtime Database detrás de interfaces, y `ViewModel`s con `StateFlow` que alimentan las pantallas Compose. Las interfaces permiten probar los ViewModels con repositorios falsos.

**Tech Stack:** Kotlin 2.2, Jetpack Compose + Material 3, Firebase BoM (Auth, Realtime Database), Credential Manager + Google ID, lifecycle-viewmodel-compose, kotlinx-coroutines (test y play-services), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-11-25-segath-firebase-design.md`

## Global Constraints

- `minSdk = 24`, un solo módulo `:app`, paquete `com.example.segath`. Textos de la app en español.
- Umbrales (comparación estricta `>`): gas 200 ppm advertencia, 300 ppm crítico; temperatura 33 °C precaución, 38 °C crítica. Siempre se comparan en °C; el interruptor °C/°F solo cambia lo que se muestra.
- Sin conexión: última lectura con más de 120 000 ms de antigüedad.
- Sin dato real, la app muestra "--"; nunca un número inventado.
- Cero elementos de prueba: sin "Simular (Dev)", sin valores aleatorios, sin alertas precargadas, sin botón Apple, sin modo invitado, sin "Alertas por correo", sin filas de Términos/Privacidad, sin `photoresistorValue`.
- Las alertas solo se generan con la app abierta. Ningún texto de la app puede prometer avisos con la app cerrada.
- El `ts` de cada lectura lo pone el servidor (`{".sv":"timestamp"}`).
- No se hacen commits de git salvo que el usuario lo pida.
- Versiones de Firebase BoM, Credential Manager y googleid se verifican en la documentación oficial al implementar; no se adivinan.
- No se puede compilar sin `google-services.json` en `app/` (lo entrega el usuario). Las pruebas se ejecutan con `./gradlew testDebugUnitTest`; si el entorno no tiene Android SDK, el usuario las corre en Android Studio.

## Cambios al diseño (decididos al planificar)

- **Vinculación con código.** Escribir solo el ID del módulo permitiría que cualquiera que lo adivine lea sus datos. Se vincula con ID + código de vinculación: el Wemos escribe `devices/{id}/pairingCode` al arrancar (constante en el sketch) y las reglas solo aceptan `users/{uid}/link {deviceId, code}` si el código coincide. Modelo: `users/{uid}/link` reemplaza a `users/{uid}/deviceId`.
- **Modo oscuro es local** (SharedPreferences), para que pantallas de login y onboarding respeten el tema. `push`, `highTemp`, `celsius` van en `users/{uid}/settings`.
- **Primera lectura al abrir la app no crea alerta** (solo fija la línea base); el estado peligroso se ve en la tarjeta principal. Lecturas "sin conexión" tampoco crean alertas.
- **`AlertType.SYSTEM` se elimina**; quedan `GAS` y `TEMPERATURE`.

## Review Focus

1. Lectura en Firebase con campos faltantes, no numéricos o NaN → se trata como "sin dato", sin cerrar la app.
2. Valores absurdos (gas 99 999, temperatura negativa) → barras acotadas y nivel crítico/normal correcto, sin desbordar.
3. Misma lectura reenviada (reconexión) o primera lectura al abrir → no duplica ni crea alertas; lectura vieja al abrir tampoco.
4. Cerrar sesión con escuchas activas, o entrar con otra cuenta → no queda dato del usuario anterior ni errores de permiso.
5. ID de módulo con espacios, `/`, `.`, `#`, `$`, `[`, `]` o vacío → rechazado antes de tocar Firebase.

---

## File Structure

`src` = `app/src/main/java/com/example/segath`, `test` = `app/src/test/java/com/example/segath`.

- `src/domain/Models.kt`: `SensorReading`, `Level`, `AlertSeverity`, `AlertType`, `AlertItem`, `NewAlert`, `UserSettings`, `AuthUser`.
- `src/domain/Thresholds.kt`: niveles, progreso, conversión de unidades, `isStale`.
- `src/domain/AlertEvaluator.kt`: detecta subidas de nivel.
- `src/domain/Validation.kt`: `isValidEmail`, `isValidPassword`, `isValidDeviceId`, `isValidPairingCode`, `authErrorMessage`.
- `src/domain/TimeFormat.kt`: `formatRelativeTime`.
- `src/data/*Repository.kt` + `Firebase*Repository.kt`: interfaces e implementaciones; `ReadingParser.kt`; `LocalPrefs.kt`; `AppContainer.kt`.
- `src/SegathApp.kt`: `Application` que crea `AppContainer`.
- `src/ui/viewmodel/*`: `SessionViewModel`, `AuthViewModel`, `MonitorViewModel`, `AlertsViewModel`, `ProfileViewModel`.
- `src/ui/theme/StatusColors.kt`; `src/ui/screen/*` (reescritos); `src/ui/components/Sparkline.kt`, `StatusComponents.kt`.
- `src/util/NotificationHelper.kt` (se mantiene) + `AlertNotifier`.
- Se eliminan: `src/ui/model/SensorModels.kt`.
- Raíz: `database.rules.json`, `docs/firebase-setup.md`, `docs/wemos/segath_wemos.ino`.

---

### Task 1: Dominio puro y validaciones

**Files:**
- Create: `src/domain/Models.kt`, `src/domain/Thresholds.kt`, `src/domain/AlertEvaluator.kt`, `src/domain/Validation.kt`, `src/domain/TimeFormat.kt`
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts` (solo `testImplementation` de `kotlinx-coroutines-test`)
- Test: `test/domain/ThresholdsTest.kt`, `test/domain/AlertEvaluatorTest.kt`, `test/domain/ValidationTest.kt`, `test/domain/TimeFormatTest.kt`

**Interfaces:**
- Produces:
  - `data class SensorReading(val gasPpm: Float, val temperatureC: Float, val tsMillis: Long)`
  - `enum class Level { NORMAL, WARNING, CRITICAL }`; `enum class AlertSeverity { CRITICAL, WARNING }`; `enum class AlertType { GAS, TEMPERATURE }`
  - `data class AlertItem(val id: String, val title: String, val description: String, val tsMillis: Long, val severity: AlertSeverity, val type: AlertType, val read: Boolean)`
  - `data class NewAlert(val title: String, val description: String, val severity: AlertSeverity, val type: AlertType)`
  - `data class UserSettings(val push: Boolean = true, val highTemp: Boolean = true, val celsius: Boolean = true)`
  - `data class AuthUser(val uid: String, val email: String, val displayName: String?)`
  - `object Thresholds { const val GAS_WARNING = 200f; GAS_CRITICAL = 300f; TEMP_WARNING = 33f; TEMP_CRITICAL = 38f; STALE_AFTER_MS = 120_000L }`
  - `fun gasLevel(ppm: Float): Level`, `fun temperatureLevel(c: Float): Level`, `fun overallLevel(r: SensorReading): Level`
  - `fun gasProgress(ppm: Float): Float` (ppm/500, acotado 0..1), `fun temperatureProgress(c: Float): Float` (c/60, acotado 0..1)
  - `fun celsiusToFahrenheit(c: Float): Float`, `fun isStale(reading: SensorReading, nowMillis: Long): Boolean`
  - `class AlertEvaluator { fun evaluate(previous: SensorReading?, current: SensorReading, highTempEnabled: Boolean): List<NewAlert> }`
  - `fun isValidEmail(s: String): Boolean`, `fun isValidPassword(s: String): Boolean` (mínimo 6), `fun isValidDeviceId(s: String): Boolean`, `fun isValidPairingCode(s: String): Boolean` (mínimo 6 caracteres, sin espacios), `fun authErrorMessage(code: String?): String`
  - `fun formatRelativeTime(tsMillis: Long, nowMillis: Long): String`

- [ ] **Step 1: Escribir las pruebas que fallan**

`ThresholdsTest`:
- `gasLevel_boundaries`: 200f→NORMAL, 200.1f→WARNING, 300f→WARNING, 300.1f→CRITICAL.
- `temperatureLevel_boundaries`: 33f→NORMAL, 33.1f→WARNING, 38f→WARNING, 38.1f→CRITICAL.
- `overallLevel_isWorstOfBoth`: gas 250 + temp 20 → WARNING; gas 100 + temp 40 → CRITICAL.
- `progress_isClampedForAbsurdValues`: `gasProgress(99999f)==1f`, `gasProgress(-5f)==0f`, `temperatureProgress(-10f)==0f`.
- `celsiusToFahrenheit_matchesFormula`: 0f→32f, 100f→212f.
- `isStale_after120s`: ts=0, now=120_000 → false; now=120_001 → true.

`AlertEvaluatorTest` (lecturas con `tsMillis` crecientes):
- `firstReading_createsNoAlert`: previous=null, gas 400 → lista vacía.
- `gasRisingToWarning_createsOneWarningGasAlert`.
- `gasRisingWarningToCritical_createsCriticalAlert`.
- `sameLevelAgain_createsNoAlert` (misma lectura reenviada y lectura distinta del mismo nivel).
- `levelFalling_createsNoAlert`.
- `temperatureAlert_suppressedWhenHighTempDisabled` (`highTempEnabled=false` → sin alerta de temperatura, la de gas sí sale).
- `gasAndTempBothRise_createsTwoAlerts`.

`ValidationTest`:
- `deviceId_acceptsSimple`: "segath-01", "A_b-9" → true.
- `deviceId_rejectsIllegalChars`: "", " ", "a b", "a/b", "a.b", "a#b", "a$b", "a[b]", "ab" (menos de 3), 33 caracteres → false.
- `email_and_password_rules`: "a@b.co" válido, "a@b", "" inválidos; contraseña de 5 inválida, de 6 válida.
- `pairingCode_rules`: "abc123" válido; "abc12", "abc 123" inválidos.
- `authErrorMessage_mapsKnownCodes`: `ERROR_INVALID_CREDENTIAL`→"Correo o contraseña incorrectos", `ERROR_EMAIL_ALREADY_IN_USE`→"Ese correo ya está registrado", `ERROR_NETWORK_REQUEST_FAILED`→"Sin conexión a internet", `ERROR_USER_NOT_FOUND`→"Correo o contraseña incorrectos", null y desconocido→"No se pudo completar la acción. Intenta de nuevo".

`TimeFormatTest`:
- `lessThanMinute`→"Hace instantes"; 5 min→"Hace 5 min"; 2 h→"Hace 2 h"; 2 días→formato "dd/MM HH:mm" (con `Locale("es")`, zona fija inyectada o `TimeZone` UTC en la prueba); ts futuro→"Hace instantes".

- [ ] **Step 2: Ejecutar y verificar que fallan**

Run: `./gradlew testDebugUnitTest --tests "com.example.segath.domain.*"`
Expected: FAIL (clases no definidas).

- [ ] **Step 3: Implementar los archivos de `domain/` con las firmas de Interfaces**

`AlertEvaluator.evaluate` compara el nivel previo y el actual de cada sensor por separado; crea alerta solo si el nivel actual > nivel previo y el actual no es NORMAL. Títulos: "Gas elevado" / "¡Fuga de gas detectada!" y "Temperatura elevada" / "¡Temperatura extrema!"; la descripción incluye el valor (p. ej. "Concentración de gas: 250 ppm" y "Temperatura: 39.0 °C"). Agregar `testImplementation(libs.kotlinx.coroutines.test)` en Gradle (alias nuevo en `libs.versions.toml`).

- [ ] **Step 4: Ejecutar y verificar que pasan**

Run: `./gradlew testDebugUnitTest --tests "com.example.segath.domain.*"`
Expected: PASS.

---

### Task 2: Artefactos de backend (reglas, guía y sketch del Wemos)

**Files:**
- Create: `database.rules.json`, `docs/firebase-setup.md`, `docs/wemos/segath_wemos.ino`

**Interfaces:**
- Produces: estructura de la base: `devices/{id}/latest`, `devices/{id}/readings/{pushId}`, `devices/{id}/pairingCode`, `users/{uid}/link {deviceId, code}`, `users/{uid}/settings {push, highTemp, celsius}`, `users/{uid}/alerts/{id} {title, description, severity, type, ts, read}`. Cuenta del Wemos: `wemos-{id}@segath.app`.

- [ ] **Step 1: Escribir `database.rules.json`**

Reglas:
- `devices/$id`: `.read` si `root.child('users/'+auth.uid+'/link/deviceId').val() === $id`; `.write` si `auth.token.email === 'wemos-'+$id+'@segath.app'`.
- `devices/$id/latest` y cada lectura: `.validate` exige `gasPpm` y `temperatureC` numéricos y `ts` numérico.
- `users/$uid`: `.read` y `.write` solo si `auth.uid === $uid`.
- `users/$uid/link`: `.validate` acepta nodo borrado o `deviceId` string + `code` string tal que `root.child('devices/'+newData.child('deviceId').val()+'/pairingCode').val() === newData.child('code').val()`.

- [ ] **Step 2: Escribir `docs/firebase-setup.md`**

Pasos numerados: crear proyecto; activar Authentication (correo/contraseña y Google); crear Realtime Database y pegar `database.rules.json`; registrar la app Android `com.example.segath` con el SHA-1 de depuración (`./gradlew signingReport`); descargar `google-services.json` a `app/` **después** de activar Google y agregar el SHA-1; crear el usuario del Wemos (`wemos-segath-01@segath.app` + contraseña); pruebas manuales con el Rules Playground (usuario vinculado lee su módulo; otro usuario no; vinculación con código incorrecto es rechazada).

- [ ] **Step 3: Escribir `docs/wemos/segath_wemos.ino`**

Usa la librería "Firebase Arduino Client Library for ESP8266 and ESP32" (verificar nombre y API vigentes en su documentación). Constantes arriba: WIFI, API key, URL de la base, `DEVICE_ID`, `PAIRING_CODE`, correo/contraseña del Wemos. Al arrancar escribe `devices/{id}/pairingCode`. Cada 5 s escribe `latest` con `ts` de servidor; cada 60 s agrega a `readings`. `float readGasPpm()` convierte `analogRead(A0)` de forma aproximada (comentario: valor aproximado, sin calibrar). `float readTemperatureC()` es la función temporal: devuelve `NAN`, con comentario "TEMPORAL: reemplazar según el sensor de la universidad". Si algún valor es `NAN`, no sube nada y lo informa por Serial.

- [ ] **Step 4: Verificación**

Run: validar JSON (`python -m json.tool database.rules.json`). Expected: sin error. El sketch se revisa leyendo (no se compila aquí; el usuario lo compila en Arduino IDE).

---

### Task 3: Capa de datos, Firebase en Gradle y contenedor

**Files:**
- Create: `src/data/ReadingParser.kt`, `src/data/AuthRepository.kt`, `src/data/DeviceRepository.kt`, `src/data/SettingsRepository.kt`, `src/data/AlertRepository.kt`, `src/data/FirebaseAuthRepository.kt`, `src/data/FirebaseDeviceRepository.kt`, `src/data/FirebaseSettingsRepository.kt`, `src/data/FirebaseAlertRepository.kt`, `src/data/LocalPrefs.kt`, `src/data/AppContainer.kt`, `src/data/GoogleSignInHelper.kt`, `src/SegathApp.kt`
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` (agregar `android:name=".SegathApp"`), `src/util/NotificationHelper.kt`
- Delete: `src/ui/model/SensorModels.kt` (sus tipos pasan a `domain/Models.kt`; actualizar importaciones)
- Test: `test/data/ReadingParserTest.kt`

**Interfaces:**
- Consumes: modelos y validaciones de la Task 1.
- Produces:
  - `fun parseReading(raw: Map<String, Any?>?): SensorReading?` en `ReadingParser.kt`
  - `interface AuthRepository { val authState: Flow<AuthUser?>; suspend fun signIn(email: String, password: String): Result<Unit>; suspend fun register(name: String, email: String, password: String): Result<Unit>; suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit>; suspend fun sendPasswordReset(email: String): Result<Unit>; fun signOut() }`
  - `interface DeviceRepository { fun observeLink(uid: String): Flow<String?>; suspend fun link(uid: String, deviceId: String, code: String): Result<Unit>; suspend fun unlink(uid: String): Result<Unit>; fun observeLatest(deviceId: String): Flow<SensorReading?>; fun observeRecent(deviceId: String, limit: Int = 60): Flow<List<SensorReading>> }`
  - `interface SettingsRepository { fun observe(uid: String): Flow<UserSettings>; suspend fun update(uid: String, settings: UserSettings): Result<Unit> }`
  - `interface AlertRepository { fun observe(uid: String): Flow<List<AlertItem>>; suspend fun add(uid: String, alert: NewAlert, tsMillis: Long): Result<Unit>; suspend fun markAllRead(uid: String): Result<Unit>; suspend fun clear(uid: String): Result<Unit> }`
  - `interface AlertNotifier { fun notify(title: String, message: String) }` (implementación con `NotificationHelper`; `notify` usa un id único por llamada)
  - `class LocalPrefs(context: Context) { var darkMode: Boolean; var onboardingSeen: Boolean }` (por defecto `darkMode = true`, `onboardingSeen = false`)
  - `class AppContainer(context: Context) { val auth: AuthRepository; val devices: DeviceRepository; val settings: SettingsRepository; val alerts: AlertRepository; val notifier: AlertNotifier; val prefs: LocalPrefs }`
  - `suspend fun GoogleSignInHelper.getIdToken(activityContext: Context): Result<String>` (Credential Manager con `GetGoogleIdOption` y `default_web_client_id`)

- [ ] **Step 1: Escribir `ReadingParserTest` (falla)**

- `parses_validMap`: `{gasPpm: 120.5, temperatureC: 28.4, ts: 1000L}` → `SensorReading(120.5f, 28.4f, 1000L)` (los números pueden llegar como `Long` o `Double`).
- `returns_null_for_null_map`, `returns_null_when_field_missing` (cada campo por separado), `returns_null_when_not_numeric` ("abc"), `returns_null_for_nan_or_infinite`, `returns_null_when_ts_not_positive`.

Run: `./gradlew testDebugUnitTest --tests "com.example.segath.data.ReadingParserTest"`
Expected: FAIL.

- [ ] **Step 2: Implementar `parseReading` y verificar que pasa**

Mismo comando. Expected: PASS.

- [ ] **Step 3: Configurar Gradle para Firebase**

Agregar plugin `com.google.gms.google-services`, Firebase BoM con `firebase-auth` y `firebase-database`, `androidx.credentials` + `credentials-play-services-auth` + `googleid`, `kotlinx-coroutines-play-services`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`. Verificar versiones vigentes en la documentación oficial. Requiere `app/google-services.json` del usuario: si no está, detenerse y pedírselo (guía en `docs/firebase-setup.md`).

- [ ] **Step 4: Implementar repositorios Firebase**

- Cada `observe*` es un `callbackFlow` sobre `ValueEventListener` / `AuthStateListener` con `awaitClose` que quita la escucha. Errores de permiso se emiten como `null`/lista vacía, no cierran la app.
- `FirebaseDeviceRepository.observeRecent` usa `limitToLast(limit)` y descarta entradas que `parseReading` rechace; devuelve orden cronológico ascendente.
- `link` escribe `users/{uid}/link` con `{deviceId, code}`; si las reglas lo rechazan, devuelve `Result.failure` con mensaje "ID o código incorrectos".
- `FirebaseAlertRepository.observe` ordena por `ts` descendente (límite 100).
- `FirebaseAuthRepository.register` crea la cuenta y guarda `displayName` con `UserProfileChangeRequest`.

- [ ] **Step 5: Implementar `LocalPrefs`, `AppContainer`, `SegathApp`, ajustar `NotificationHelper`**

`NotificationHelper` mantiene `createNotificationChannel` y `showSystemAlertNotification`; el texto del canal pasa a "Notificaciones de gas y temperatura alta".

- [ ] **Step 6: Verificar compilación**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL (las pantallas aún usan tipos viejos solo si no se migraron; corregir importaciones de `AlertItem`/`AlertSeverity`/`AlertType` hacia `domain`).

---

### Task 4: ViewModels

**Files:**
- Create: `src/ui/viewmodel/SessionViewModel.kt`, `AuthViewModel.kt`, `MonitorViewModel.kt`, `AlertsViewModel.kt`, `ProfileViewModel.kt`, `ViewModelFactories.kt`
- Test: `test/ui/viewmodel/MonitorViewModelTest.kt`, `AlertsViewModelTest.kt`, `test/fakes/Fakes.kt` (repositorios y notificador falsos)

**Interfaces:**
- Consumes: interfaces de repositorios y `AlertEvaluator`, `isStale`, `overallLevel` (Tasks 1 y 3).
- Produces:
  - `class SessionViewModel(auth: AuthRepository, prefs: LocalPrefs)`: `val user: StateFlow<AuthUser?>`, `val sessionReady: StateFlow<Boolean>` (false hasta la primera emisión de `authState`), `val onboardingSeen: StateFlow<Boolean>`, `val darkMode: StateFlow<Boolean>`, `fun finishOnboarding()`, `fun setDarkMode(Boolean)`, `fun signOut()`
  - `data class AuthUiState(val loading: Boolean = false, val error: String? = null, val resetSent: Boolean = false)`; `class AuthViewModel(auth: AuthRepository)`: `val state: StateFlow<AuthUiState>`, `fun signIn(email, password)`, `fun register(name, email, password)`, `fun signInWithGoogle(idToken: String)`, `fun sendReset(email)`, `fun clearError()`. Valida con `isValidEmail`/`isValidPassword` antes de llamar y devuelve mensajes en español.
  - `sealed interface MonitorUiState { data object Loading; data object NoDevice; data class Ready(val reading: SensorReading?, val history: List<SensorReading>, val stale: Boolean, val level: Level?) }`; `class MonitorViewModel(auth, devices, alerts, settings, notifier: AlertNotifier, clock: () -> Long)`: `val state: StateFlow<MonitorUiState>`, `suspend fun link(id: String, code: String): Result<Unit>` (valida con `isValidDeviceId`/`isValidPairingCode` antes de llamar al repositorio). Recalcula `stale` cada 15 s con el reloj.
  - `class AlertsViewModel(auth, alerts)`: `val alerts: StateFlow<List<AlertItem>>`, `val unreadCount: StateFlow<Int>`, `fun markAllRead()`, `fun clear()`
  - `class ProfileViewModel(auth, devices, settings)`: `val settings: StateFlow<UserSettings>`, `val deviceId: StateFlow<String?>`, `fun update(UserSettings)`, `fun unlink()`

- [ ] **Step 1: Escribir las pruebas que fallan** (con `runTest` y repositorios falsos que emiten a voluntad)

`MonitorViewModelTest`:
- `noUser_emitsNoDevice_andNoLeak`: usuario null → `NoDevice`.
- `userWithoutLink_emitsNoDevice`.
- `linkedWithoutReading_emitsReadyWithNullReading`: `Ready(reading=null, level=null, stale=false)`.
- `freshReading_isNotStale_andHasLevel`.
- `readingOlderThan120s_isStale_afterClockAdvances`.
- `firstReading_createsNoAlert`; `then risingGas_createsOneAlert_andNotifiesWhenPushEnabled`.
- `pushDisabled_savesAlert_butDoesNotNotify`.
- `staleFirstReading_createsNoAlert`.
- `sameReadingRedelivered_createsNoDuplicateAlert`.
- `switchingUser_resetsBaseline_andShowsNothingFromPreviousUser`.
- `link_rejectsInvalidIdWithoutCallingRepository` (id "a/b").

`AlertsViewModelTest`:
- `unreadCount_countsOnlyUnread`; `markAllRead_clearsBadge`; `clear_emptiesList`.

Run: `./gradlew testDebugUnitTest --tests "com.example.segath.ui.viewmodel.*"`
Expected: FAIL.

- [ ] **Step 2: Implementar los ViewModels y `ViewModelFactories.kt`** (fábricas con `viewModelFactory { initializer { ... } }` usando `AppContainer` desde `SegathApp`)

`MonitorViewModel` usa `flatMapLatest` sobre `uid` → vínculo → lecturas, de modo que cambiar de usuario cancela las escuchas anteriores y reinicia la línea base de `AlertEvaluator`.

- [ ] **Step 3: Ejecutar y verificar que pasan**

Same command. Expected: PASS.

---

### Task 5: Tema y componentes visuales

**Files:**
- Create: `src/ui/theme/StatusColors.kt`, `src/ui/components/Sparkline.kt`, `src/ui/components/StatusComponents.kt`
- Modify: `src/ui/screen/Components.kt`, `SplashScreen.kt`, `OnboardingScreen.kt` (colores fijos → `MaterialTheme.colorScheme`; textos honestos)
- Test: `test/ui/components/SparklineTest.kt`

**Interfaces:**
- Produces:
  - `fun Level?.color(): Color` (NORMAL→`DarkGreenPrimary`, WARNING→`WarningOrange`, CRITICAL→`AlertRed`, null→gris `onSurfaceVariant`; como `@Composable`)
  - `fun normalizeSeries(values: List<Float>, min: Float, max: Float): List<Float>` (0..1, acotado; lista vacía → vacía; `max <= min` → todos 0.5)
  - `@Composable fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier)` (Canvas; con menos de 2 puntos no dibuja)
  - `@Composable fun StatusHeroCard(level: Level?, stale: Boolean, lastUpdateText: String)`: títulos "Todo en orden" / "Precaución" / "Peligro" / "Sin datos del módulo"; si `stale`: "Sin conexión · {lastUpdateText}"
  - `@Composable fun SensorCard(title: String, icon: ImageVector, valueText: String, level: Level?, progress: Float, history: List<Float>, dimmed: Boolean)`
  - `EmptyStateView`, `LoadingStateView`, `ErrorStateView` conservan firmas pero usan el tema.

- [ ] **Step 1: Escribir `SparklineTest` (falla)**: `normalizeSeries_scalesToUnit`, `normalizeSeries_clampsOutOfRange`, `normalizeSeries_emptyAndFlat`.

Run: `./gradlew testDebugUnitTest --tests "com.example.segath.ui.components.*"`
Expected: FAIL.

- [ ] **Step 2: Implementar `normalizeSeries` y los composables; migrar colores fijos** (`GloomyBlack`, `NeonGreen`, `TextLight`, `TextMuted`, `DarkSurface*` solo permanecen definidos en `Color.kt`/`Theme.kt`). Onboarding: quitar "precisión milimétrica", "24/7" y "Arduino"; hablar de "módulo Wemos" y aclarar que los avisos llegan "mientras la app esté abierta".

- [ ] **Step 3: Ejecutar y verificar que pasa**

Same command. Expected: PASS. Luego `./gradlew assembleDebug` → BUILD SUCCESSFUL.

---

### Task 6: Autenticación real y flujo principal

**Files:**
- Modify: `src/MainActivity.kt`, `src/ui/screen/AuthScreens.kt`
- Test: ninguna nueva (la lógica está probada en Tasks 1 y 4); verificación manual abajo.

**Interfaces:**
- Consumes: `SessionViewModel`, `AuthViewModel`, `GoogleSignInHelper`.
- Produces: `LoginScreen(state: AuthUiState, onSignIn: (String, String) -> Unit, onGoogle: () -> Unit, onNavigateToRegister: () -> Unit, onNavigateToForgotPassword: () -> Unit)`, `RegisterScreen(state, onRegister: (String, String, String) -> Unit, onNavigateToLogin: () -> Unit)`, `ForgotPasswordScreen(state, onSend: (String) -> Unit, onBackToLogin: () -> Unit)`.

- [ ] **Step 1: Reescribir las tres pantallas** con `MaterialTheme`, mostrando `state.error`, deshabilitando botones mientras `state.loading`, y "Correo enviado" solo cuando `state.resetSent`. Quitar botón Apple, "Omitir por ahora" y el diálogo de invitado. Campo de contraseña con mostrar/ocultar. El botón Google obtiene el token con `GoogleSignInHelper` y llama a `signInWithGoogle`.

- [ ] **Step 2: Reescribir `MainActivity`**: mientras `!sessionReady` mostrar splash; si hay usuario → `MainScreen`; si no y `!onboardingSeen` → onboarding; si no → login/registro/recuperación. Quitar `userEmail`, `isDarkMode` y `isCelsius` como estado de la actividad y el hack "Usuario (Notificación)". Mantener la solicitud de `POST_NOTIFICATIONS` al entrar. El extra `NAVIGATE_TO="alerts"` abre la pestaña Alertas cuando ya hay sesión.

- [ ] **Step 3: Verificar**

Run: `./gradlew assembleDebug` → BUILD SUCCESSFUL. Manual (usuario, con `google-services.json`): registrar cuenta, cerrar y reabrir la app (sigue con sesión), contraseña errónea muestra "Correo o contraseña incorrectos", recuperación envía correo real, Google entra.

---

### Task 7: Monitoreo y vinculación del módulo

**Files:**
- Modify: `src/ui/screen/MonitorScreen.kt`, `src/ui/screen/MainScreen.kt` (parcial: cableado de la pestaña Monitoreo)
- Create: `src/ui/screen/LinkDeviceScreen.kt`

**Interfaces:**
- Consumes: `MonitorViewModel`/`MonitorUiState`, `StatusHeroCard`, `SensorCard`, `gasProgress`, `temperatureProgress`, `celsiusToFahrenheit`, `formatRelativeTime`.
- Produces: `MonitorScreen(state: MonitorUiState, isCelsius: Boolean, nowMillis: Long, onLink: suspend (String, String) -> Result<Unit>)`; `LinkDeviceScreen(onLink: suspend (String, String) -> Result<Unit>)` con campos "ID del módulo" y "Código de vinculación", error visible y botón con carga.

- [ ] **Step 1: Reescribir `MonitorScreen`** según los estados del diseño: `Loading`→`LoadingStateView`; `NoDevice`→`LinkDeviceScreen`; `Ready` sin lectura→"--" en ambas tarjetas y "Sin datos del módulo"; `stale`→tarjetas atenuadas con "Sin conexión · hace X"; normal/advertencia/crítico con colores de nivel. Mini gráfico con `history` (gas y temperatura de cada tarjeta; en °F convertir solo para mostrar). Eliminar botones de simulación, valores aleatorios, "En línea" fijo y "Placeholder".

- [ ] **Step 2: Verificar**

Run: `./gradlew assembleDebug` → BUILD SUCCESSFUL. Manual: sin vínculo aparece la pantalla de vinculación; con ID/código correctos y sin datos en la base aparece "--"; escribir a mano en la consola `devices/{id}/latest` cambia la pantalla en vivo; dejar la lectura vieja (>2 min) la atenúa; cambiar °C/°F no cambia colores ni alertas.

---

### Task 8: Alertas y perfil

**Files:**
- Modify: `src/ui/screen/AlertsScreen.kt`, `src/ui/screen/ProfileScreen.kt`, `src/ui/screen/MainScreen.kt` (terminar cableado, insignia de no leídas, quitar listas locales)

**Interfaces:**
- Consumes: `AlertsViewModel`, `ProfileViewModel`, `SessionViewModel`, `formatRelativeTime`.
- Produces: `AlertsScreen(alerts: List<AlertItem>, nowMillis: Long, onClear: () -> Unit)`; `ProfileScreen(user: AuthUser, settings: UserSettings, deviceId: String?, isDarkMode: Boolean, onSettingsChange: (UserSettings) -> Unit, onDarkModeChange: (Boolean) -> Unit, onUnlink: () -> Unit, onLogout: () -> Unit)`.

- [ ] **Step 1: Reescribir `AlertsScreen`**: tarjeta con icono por tipo (gas / temperatura), color por severidad, hora relativa, punto de "no leída"; "Limpiar todo" con confirmación; vacío: "Sin alertas · Todo en orden". Abrir la pestaña llama `markAllRead()`. Quitar "Crear Alerta de Prueba".

- [ ] **Step 2: Reescribir `ProfileScreen`**: cabecera con nombre real (`displayName` o parte local del correo) y correo; sección "Mi módulo" (ID y botón "Desvincular" con confirmación, o "Sin módulo vinculado"); ajustes: modo oscuro (local), unidad de temperatura, notificaciones en el teléfono, alertas de temperatura (subtítulo "Avisar cuando pase de 33 °C"). Quitar "Alertas por correo", Términos y Privacidad; versión leída de `BuildConfig`/`PackageInfo`, no texto fijo. Cerrar sesión llama `signOut()`.

- [ ] **Step 3: Reescribir `MainScreen`**: barra inferior con insignia = `unreadCount`; títulos de barra superior; sin `alertsList`, sin `isLoading`/`isErrorState` de prueba; ViewModels obtenidos con las fábricas.

- [ ] **Step 4: Verificar**

Run: `./gradlew assembleDebug testDebugUnitTest` → BUILD SUCCESSFUL y todas las pruebas PASS. Manual: subir `gasPpm` de 100 a 250 en la consola con la app abierta crea una alerta y una notificación; reenviar el mismo valor no duplica; bajar y subir otra vez crea otra; con "Notificaciones" apagadas se guarda la alerta pero no suena notificación; cerrar sesión y entrar con otra cuenta no muestra alertas de la anterior.

---

### Task 9: Limpieza final y revisión

**Files:**
- Modify: cualquiera que aún contenga restos.

- [ ] **Step 1: Buscar restos de prueba**

Run: `grep -rniE "simul|placeholder|Random|\(Dev\)|Apple|Invitado|Omitir por ahora|photoresistor|Prueba|usuario@segath|@segath.io|emailAlerts|Términos|Privacidad" app/src/main`
Expected: sin resultados (salvo comentarios legítimos que se revisan uno a uno; `Omitir` del onboarding es válido).

- [ ] **Step 2: Buscar colores fijos fuera del tema**

Run: `grep -rnE "GloomyBlack|NeonGreen|TextLight|TextMuted|DarkSurface" app/src/main/java --include=*.kt | grep -v "ui/theme/"`
Expected: sin resultados.

- [ ] **Step 3: Suite completa**

Run: `./gradlew clean testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, todas las pruebas PASS.

- [ ] **Step 4: Recorrer el diseño punto por punto** (objetivos 1 a 7, lo que se elimina, entregables) y anotar cualquier diferencia en el mensaje final.
