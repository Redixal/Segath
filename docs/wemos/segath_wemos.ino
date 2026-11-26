// Segath - módulo Wemos D1 R1 (ESP8266, formato Arduino Uno)
// Lee gas (MQ-2 en A0) y temperatura (DHT11 en GPIO4), y los sube a Firebase Realtime Database.
//
// Librería: "Firebase Arduino Client Library for ESP8266 and ESP32" (Mobizt).
// Verifica los nombres de la API contra el README de la versión que instales.

#include <ESP8266WiFi.h>
#include <Firebase_ESP_Client.h>
#include <addons/TokenHelper.h>
#include <DHT.h>   // librería "DHT sensor library" de Adafruit (instala también "Adafruit Unified Sensor")

// ======== CONFIGURACIÓN (rellenar) ========
#define WIFI_SSID      "REDMI Note 17 5G"
#define WIFI_PASSWORD  "israel2026"
#define API_KEY        "AIzaSyAdjHcXoERS-VgAKrt93C9xhCnl_-SyGo0"   // Browser key de Firebase (sin restricción de app); la Android key bloquea al Wemos
#define DATABASE_URL   "https://segath-01-default-rtdb.firebaseio.com"
#define DEVICE_ID      "segath-02"
#define PAIRING_CODE   "segath2026"       // 6+ caracteres, sin espacios; se escribe igual en la app
#define DEVICE_EMAIL   "wemos-segath-02@segath.app"
#define DEVICE_PASSWORD "segath2026"
// DHT11 (temperatura): pin de datos en GPIO4 (en la placa D1 R1 está serigrafiado como D4).
// Se usa el número de GPIO para no depender del mapa de nombres de la placa elegida.
#define DHT_PIN 4
// Si algún día no hay sensor conectado, ponlo en false: la temperatura irá como 0 (relleno, NO es una medición).
#define HAS_TEMP_SENSOR true
// ==========================================

const unsigned long LATEST_EVERY_MS  = 5000;   // lectura actual
const unsigned long HISTORY_EVERY_MS = 60000;  // historial

FirebaseData fbdo;
FirebaseAuth auth;
FirebaseConfig config;

unsigned long lastLatest = 0;
unsigned long lastHistory = 0;
bool pairingWritten = false;

// Valor APROXIMADO, sin calibrar: escala lineal 0..1023 -> 0..1000 ppm.
float readGasPpm() {
  int raw = analogRead(A0);
  return raw * 1000.0f / 1023.0f;
}

DHT dht(DHT_PIN, DHT11);

// DHT11: devuelve NAN si la lectura falla (en ese caso no se sube nada).
float readTemperatureC() {
#if HAS_TEMP_SENSOR
  return dht.readTemperature();
#else
  return 0.0f;
#endif
}

String basePath() {
  return String("/devices/") + DEVICE_ID;
}

bool uploadReading(const String& path, bool push, float gas, float temp) {
  FirebaseJson json;
  json.set("gasPpm", gas);
  json.set("temperatureC", temp);
  json.set("ts/.sv", "timestamp");  // marca de tiempo del servidor
  bool ok = push ? Firebase.RTDB.pushJSON(&fbdo, path, &json)
                 : Firebase.RTDB.setJSON(&fbdo, path, &json);
  if (!ok) {
    Serial.print("Error al subir: ");
    Serial.println(fbdo.errorReason());
  }
  return ok;
}

void setup() {
  Serial.begin(115200);
  dht.begin();
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("Conectando a WiFi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(300);
    Serial.print(".");
  }
  Serial.println(" listo");

  config.api_key = API_KEY;
  config.database_url = DATABASE_URL;
  auth.user.email = DEVICE_EMAIL;
  auth.user.password = DEVICE_PASSWORD;
  config.token_status_callback = tokenStatusCallback;
  Firebase.reconnectWiFi(true);
  Firebase.begin(&config, &auth);
}

void loop() {
  if (!Firebase.ready()) return;

  if (!pairingWritten) {
    pairingWritten =
        Firebase.RTDB.setString(&fbdo, basePath() + "/pairingCode", PAIRING_CODE);
    if (!pairingWritten) {
      Serial.print("Error al escribir el código de vinculación: ");
      Serial.println(fbdo.errorReason());
    }
  }

  unsigned long now = millis();

  if (now - lastLatest >= LATEST_EVERY_MS) {
    lastLatest = now;
    float gas = readGasPpm();
    float temp = readTemperatureC();
    if (isnan(gas) || isnan(temp)) {
      Serial.println("Lectura inválida (NAN): no se sube nada.");
    } else {
      uploadReading(basePath() + "/latest", false, gas, temp);
      if (now - lastHistory >= HISTORY_EVERY_MS || lastHistory == 0) {
        lastHistory = now;
        uploadReading(basePath() + "/readings", true, gas, temp);
      }
    }
  }
}
