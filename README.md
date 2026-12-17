# NutriCata

Aplicación Android en español diseñada para analizar la calidad nutricional de los alimentos, estimar calorías a partir de fotografías de platos, recibir alertas alimentarias personalizadas y gestionar la lista de la compra con control del gasto en tiempo real.

---

## Funcionalidades principales

### 1. Escáner y análisis cualitativo de productos
- **Escaneo en tiempo real** mediante CameraX y ML Kit (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `Code 128`, `QR`), con soporte de linterna y lectura desde fotos de la galería mediante Android Photo Picker.
- **Consulta de catálogo real** a través de la API de **Open Food Facts** (búsqueda por código de barras o por nombre/marca) con caché local en Room.
- **Evaluación nutricional completa**: Nutri-Score, clasificación NOVA (1–4), Eco-Score, detección de aceite de palma, aditivos, alérgenos, semáforo de nutrientes y resumen nutricional por cada 100 g (energía, proteínas, hidratos, grasas y fibra).

### 2. Estimador de calorías por foto y diario de comidas
- **Análisis visual de platos**: fotografía o selecciona cualquier plato para estimar rango calórico (mínimo, medio y máximo), macronutrientes, nivel de azúcares y sal, ingredientes detectados y puntuación cualitativa mediante **Firebase AI Logic (Gemini)**.
- **Pistas previas y preguntas guía interactivas**: permite indicar el método de cocinado, peso aproximado o detalles libres antes o después del primer análisis para recalcular y estrechar el rango calórico.
- **Resumen diario**: registra comidas tanto desde el análisis de fotos como desde productos escaneados y consulta el acumulado diario sincronizado en la nube.

### 3. Alertas alimentarias y Modo Familia
- Perfiles de salud configurables con alertas automáticas (visuales y hápticas) al escanear productos o analizar platos:
  - Productos ultraprocesados o de baja calidad nutricional
  - Gluten (celiaquía)
  - Azúcares elevados (diabetes)
  - Sal elevada (hipertensión)
  - Lactosa
  - Frutos secos
- Soporte para **múltiples perfiles** y **Modo Familia** (combina las restricciones de todos los perfiles activos).

### 4. Comparador cualitativo y alternativas más sanas
- Compara hasta **3 productos lado a lado** con veredicto automático y matriz de criterios cualitativos.
- Buscador integrado de **alternativas más saludables** dentro de la categoría del producto analizado.

### 5. Lista de la compra inteligente y carrito en tiempo real
- Sincronizada en la nube con **Firebase Firestore** (protegida con **Google Sign-In** mediante Jetpack Credential Manager).
- **Cálculo en vivo del carrito**: total acumulado en el carrito, importe pendiente estimado, total previsto y barra de progreso frente al presupuesto fijado.
- **Asistente inteligente**: genera propuestas de lista de compra adaptadas al perfil de salud activo.
- **Lectura de tickets del supermercado**: extrae artículos y precios desde la foto de un ticket de compra para actualizar el carrito y guardar el **historial de precios**.

### 6. Historial y despensa local
- Guarda productos escaneados con filtros rápidos (`NOVA 1–2`, `Nutri-Score A–B`, `Sin aditivos`) y comparativas guardadas para consultarlas sin conexión.

---

## Arquitectura y tecnologías

El proyecto sigue una arquitectura modular por capas (`ui`, `domain`, `data`, `ai`) escrita íntegramente en **Kotlin**:

- **Interfaz:** Jetpack Compose + Material Design 3 (`enableEdgeToEdge`, tema claro/oscuro, navegación adaptativa con `NavigationBar` y `NavigationRail` para pantallas grandes).
- **Estado y navegación:** `ViewModel`, `StateFlow` / `collectAsStateWithLifecycle` y Navigation Compose.
- **IA multimodal:** Firebase AI Logic (`Firebase.ai`) con esquemas JSON estructurados, control de timeouts y respaldo automático entre modelos, protegido con **Firebase App Check**.
- **Persistencia local:** Room (productos escaneados y comparativas) y DataStore Preferences (perfiles de alertas alimentarias).
- **Backend y autenticación:** Firebase Authentication (Google Sign-In vía `CredentialManager`) y Cloud Firestore.
- **Red e imágenes:** Retrofit, OkHttp, Moshi y Coil.
- **Visión artificial en dispositivo:** CameraX + ML Kit Barcode Scanning.

---

## Estructura del proyecto

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Punto de entrada, App Check y navegación principal
├── ai/                          # Analizadores Gemini (platos, tickets, asistente de compra) y App Check
├── data/
│   ├── local/                   # Base de datos Room, DAOs, entidades y DataStore de perfiles
│   ├── remote/                  # Cliente Retrofit y DTOs de Open Food Facts
│   └── repository/              # Repositorios de productos, lista de compra y diario diario
├── domain/
│   ├── logic/                   # Motor de evaluación cualitativa y motor de alertas de salud
│   └── model/                   # Modelos de dominio y calculadoras
└── ui/
    ├── auth/                    # Flujo de Google Sign-In con Credential Manager
    ├── components/              # Tarjetas, badges, diálogos y hojas reutilizables
    ├── screens/                 # Escáner, Foto de plato, Comparador, Lista e Historial
    ├── theme/                   # Paleta, tipografía y formas Material 3
    └── viewmodel/               # ViewModels de estado de pantalla
```

---

## Requisitos y configuración

- **Android Studio** compatible con **AGP 9.1.1** y **Kotlin 2.4.x**
- **JDK 11**
- **minSdk:** 24 · **targetSdk / compileSdk:** 36

### Configuración de Firebase
1. Configura tu proyecto de Firebase con **Authentication (Google)**, **Cloud Firestore**, **Firebase AI Logic** y **App Check**.
2. Coloca el archivo `google-services.json` en `app/google-services.json`.
3. Mantén tus variables sensibles fuera del control de versiones (gestionadas mediante `.env` / Secrets Gradle Plugin, usando `.env.example` como plantilla).

---

## Compilación y pruebas

```bash
# Compilar APK de depuración
./gradlew assembleDebug

# Ejecutar pruebas unitarias locales
./gradlew :app:testDebugUnitTest
```

> **Nota:** La carpeta `app/src/test/java/com/example/` incluye pruebas unitarias de lógica nutricional (`HealthAlertEngineTest`), perfiles y diario (`MultiProfileAndDiaryTest`) y cálculos del carrito (`ShoppingCalculatorTest`).
