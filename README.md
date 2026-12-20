# KADAI · Acepta el reto

Aplicación Android nativa para organizar **retos diarios entre grupos privados de amigos**. Cada día se publica un reto global a una hora aleatoria; los miembros suben una foto o un vídeo como prueba, el grupo vota si la prueba es válida y se calcula una puntuación que alimenta un **ranking acumulativo por grupo**.

Proyecto final de *Programación de Aplicaciones Móviles Nativas* (PAMN), ULPGC — **Grupo 24** · versión 1.2.

## Autores y organización del equipo

| Integrante | Módulos principales |
|---|---|
| Oussama Ezzaim Driouch | Arquitectura base, navegación, inicio y reto diario, grupos y ranking, autenticación, rediseño UI (`SwipeToVote`, `ChallengeCard`), integración con Firebase (Auth, Firestore, Storage, FCM), Cloud Functions, reglas de seguridad, pruebas y documentación |
| Nahome Arere | Módulo inicial de perfil, edición de perfil, galerías, favoritos, notificaciones, administración del catálogo, ajustes y controles de votación/reacciones (`P-17`…`P-25`, `C-09`) |

### Reparto inicial, evolución y síntesis de aportaciones individuales

1. **Planificación inicial y trabajo en paralelo**: el proyecto arrancó definiendo la especificación ([`documentacion/proyect_description.md`](documentacion/proyect_description.md)), la arquitectura hexagonal por capas (`app/`, `ui/`, `domain/`, `data/`, `di/`), 12 modelos de dominio, interfaces de repositorio y `Fake*Repository` con `MockData` para permitir el desarrollo simultáneo de pantallas sin esperar al backend. El catálogo de tareas y su evolución figuran en [`documentacion/Pantallas_y_Tareas.md`](documentacion/Pantallas_y_Tareas.md) y [`documentacion/Reparto.md`](documentacion/Reparto.md).
2. **Aportación de Oussama Ezzaim Driouch** *(53 commits en el historial entre `Oussama Ezzaim Driouch` y `oussama`)*:
   - Diseño inicial del tema oscuro KADAI, boceto de pantallas (`LoginScreen`, `HomeScreen`), arquitectura hexagonal, puertos de dominio, repositorios falsos y navegación centralizada (`Routes`, `KadaiNavHost`, `KadaiBottomNav`).
   - Implementación completa de los módulos de **Autenticación** (`P-01`…`P-04` con Credential Manager / Google Sign-In), **Inicio y reto diario** (`P-05`…`P-09`, `P-16`, `P-23`) y **Grupos y ranking** (`P-10`…`P-15`).
   - Integración de la rama social sobre `development`, adaptación de los adaptadores reales de Firebase (`data/firebase/*`), desarrollo del backend en Python (`functions/main.py`, `functions/kadai_rules.py`, `functions/catalog.py`) y redacción de las reglas de seguridad (`firestore.rules`, `storage.rules`).
   - Rediseño visual final (`ChallengeCard` con cuenta atrás animada, `SwipeToVote`, `KadaiMotion`, `UserAvatar`, `ChallengeDetailScreen` unificada), manejo centralizado de errores (`userMessage`), *insets*, localización parcial (`strings.xml`), tests unitarios, Compose UI Tests, tests en el emulador de Firestore, recorrido E2E y documentación técnica.
   - Versión 1.1: captura de pruebas solo con la cámara de la app (CameraX) con revisión y recorte de foto y vídeo (Media3 Transformer), notificaciones push por categorías con apertura directa de la pantalla, códigos de invitación aleatorios y regenerables, y tema claro/oscuro seleccionable.
3. **Aportación de Nahome Arere** *(11 commits en la rama `Nahom/P-17-profil`)*:
   - Implementación de las pantallas y flujos del módulo de **Perfil y funcionalidades sociales** (`P-17`…`P-25`): perfil (`ProfileScreen`), edición de perfil (`EditProfileScreen`), galería propia (`MyGalleryScreen`), galería de otro usuario (`UserGalleryScreen`), favoritos (`FavoritesScreen`), notificaciones (`NotificationsScreen`), administración del catálogo de retos (`ChallengeCatalogScreen`) y configuración (`SettingsScreen`).
   - Controles iniciales de votación y reacciones (`C-09`: `VoteButtons` / `ReactionBar` / `ProofSocialControls`) y conexión de sus rutas en `Routes`, `KadaiNavHost` y `KadaiApp`.
   - *Cambio durante la integración*: al fusionar `Nahom/P-17-profil` en `development`, las pantallas de perfil y sociales se conectaron a los ViewModels reactivos y a los puertos definitivos de Firebase en `854ba37` para mantener consistencia visual y compatibilidad con las reglas de seguridad y la validación por grupo; posteriormente `VoteButtons` evolucionó a `SwipeToVote` en `46659d8`.

## Objetivos

- Ofrecer un recorrido completo: registro, grupos, reto del día, entrega de pruebas, votación, cierre y ranking.
- Separar responsabilidades con una arquitectura hexagonal / Clean Architecture que permita cambiar el backend sin tocar la interfaz ni el dominio.
- Mover las reglas que no pueden quedar en manos del cliente (publicación, cierre, puntos) a un backend propio con reglas de seguridad verificadas.

## Funcionalidades

- **Cuenta**: registro, inicio de sesión con correo o Google, recuperación de contraseña, cierre de sesión y borrado de cuenta con todos sus datos.
- **Grupos privados**: crear con foto, unirse con un código de invitación aleatorio de 10 caracteres (mayúsculas, minúsculas y números; el admin puede regenerarlo), compartir el código, gestionar miembros (expulsar), abandonar y eliminar.
- **Reto diario**: publicación automática a una hora aleatoria entre las 08:00 y las 17:00 (hora de Madrid), con cuenta atrás hasta el cierre.
- **Pruebas**: foto (≤ 10 MB) o vídeo (≤ 50 MB y 30 s) **capturados con la cámara de la app** (no desde la galería); antes de enviar se revisan y se recortan; se pueden sustituir mientras el reto está abierto; reproductor de vídeo integrado (Media3 ExoPlayer). Las fotos de perfil y de grupo sí se eligen de la galería.
- **Votación**: gesto deslizante deliberado (`SwipeToVote`, con acciones de accesibilidad para TalkBack); un voto por usuario y prueba en cada grupo; nadie puede votar su propia prueba; una prueba es válida con al menos un 50 % de votos positivos (sin votos, válida).
- **Puntuación**: 100 por completar + 10 × (N − posición) + rapidez (100 − minutos desde la publicación), calculada al cerrar el reto.
- **Ranking e historial** por grupo, con puntos acumulados y retos pasados.
- **Social**: reacciones con emojis (`ReactionBar`), favoritos, galería propia y de otros miembros, rachas.
- **Notificaciones** dentro de la app y push en tres canales de Android (*Retos diarios*, *Actividad de tus grupos*, *Reacciones y votos*): nuevo reto, recordatorio 2 h antes del cierre, resultados personales, nuevas pruebas, nuevos miembros, votos y reacciones. Al tocar una se abre la pantalla correspondiente.
- **Apariencia**: tema claro, oscuro o el del sistema (Ajustes → Apariencia).
- **Administración**: catálogo de retos con propuestas de los usuarios (aprobar/rechazar) y publicación manual para la demo.

## Capturas

| Inicio de sesión | Inicio (rediseño) | Reto del día |
|---|---|---|
| ![Login](documentacion/capturas/01_login.png) | ![Inicio](documentacion/capturas/02_inicio.png) | ![Reto](documentacion/capturas/07_reto_detalle.png) |

| Grupo | Pruebas y votación (`SwipeToVote`) | Ranking | Perfil |
|---|---|---|---|
| ![Grupo](documentacion/capturas/03_grupo.png) | ![Pruebas](documentacion/capturas/04_pruebas_grupo.png) | ![Ranking](documentacion/capturas/05_ranking.png) | ![Perfil](documentacion/capturas/06_perfil.png) |

| Cámara de la app | Revisión y recorte | Invitación (tema claro) | Ajustes (tema oscuro) |
|---|---|---|---|
| ![Cámara](documentacion/capturas/08_camara.png) | ![Revisión](documentacion/capturas/09_revision_recorte.png) | ![Invitación](documentacion/capturas/10_invitacion.png) | ![Ajustes](documentacion/capturas/11_ajustes.png) |

*(Capturas tomadas en el emulador `Medium_Phone_API_36.1` con la compilación de demostración `-Pkadai.demo=true`.)*

## Tecnologías

| Ámbito | Tecnología | Versión |
|---|---|---|
| Lenguaje | Kotlin | 2.3.21 |
| Build | Android Gradle Plugin · Gradle (wrapper) | 8.13.2 · 8.13 |
| SDK | `minSdk` 24 · `targetSdk` / `compileSdk` 36 | — |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3, Navigation Compose | 2.8.3 |
| Estado | ViewModel + `StateFlow`, Lifecycle | 2.9.4 |
| Multimedia | Coil (+ `coil-video`), Media3 ExoPlayer y Transformer | 2.7.0 · 1.11.1 |
| Cámara | CameraX (core, camera2, lifecycle, video, view) | 1.6.2 |
| Backend | Firebase BoM: Auth, Firestore, Storage, Messaging, Functions | 35.2.0 |
| Login con Google | Credential Manager + Google ID | 1.6.0 · 1.2.1 |
| Funciones | Python 3.14, `firebase_functions`, región `europe-west1` | 0.5 |
| Pruebas | JUnit 4, Compose UI Test, pytest, Firebase Emulator Suite | JUnit 4.13.2 · CLI 15.37.0 |

Herramientas necesarias: una versión de Android Studio compatible con AGP 8.13, con **JDK 21** (con JDK 25 en el `PATH`, fijar `JAVA_HOME` a JDK 21 antes de ejecutar Gradle), Node.js 20+ y Firebase CLI 15+ (solo para el backend/emulador), Python 3.14 (solo para las funciones).

## Arquitectura (resumen)

Arquitectura **hexagonal / Clean Architecture** con una única `MainActivity` y Compose:

```
app/        Contenedor Compose (Scaffold, NavHost, barra inferior)
ui/         Pantallas (Route + Screen), ViewModels con StateFlow<UiState>, componentes
domain/     Modelos puros, puertos (interfaces de repositorio) y reglas de negocio
data/       Adaptadores: firebase/ (real) y repository/ + mock/ (en memoria)
di/         AppContainer: único sitio donde se eligen y crean las implementaciones
functions/  Cloud Functions en Python: publicación, cierre, puntos, notificaciones
```

`domain` no depende de Android ni de Firebase; la UI solo conoce los puertos. Cambiar entre Firebase, el emulador o los datos de demostración es una decisión de `AppContainer`. Toda la explicación (capas, flujos, modelo de datos, reglas y decisiones) está en [`documentacion/DEFENSA.md`](documentacion/DEFENSA.md).

## Configuración, compilación y ejecución

1. Clonar el repositorio y abrirlo en Android Studio con **JDK 21**.
2. `app/google-services.json` del proyecto Firebase `kodai-pamn` ya está incluido (es configuración pública del cliente; la seguridad la imponen las reglas). Para usar otro proyecto, sustitúyelo por el tuyo.
3. Para el login con Google en tu equipo, añade la huella SHA-1 de tu clave de depuración en *Firebase Console → Configuración del proyecto → Tus apps*:
   ```powershell
   .\gradlew.bat signingReport
   ```
4. Compilar, generar APK o instalar:

| Variante | Comando | Backend |
|---|---|---|
| Normal (APK conectada a Firebase) | `.\gradlew.bat assembleDebug` / `installDebug` | Firebase real (`kodai-pamn`) |
| Emuladores | `.\gradlew.bat installDebug "-Pkadai.emulators=true"` | Firebase Emulator Suite en el PC (`10.0.2.2`) |
| Demo sin red | `.\gradlew.bat installDebug "-Pkadai.demo=true"` | [Kadai Demo](documentacion/DEMO.md) · cinco cuentas locales con acceso directo |

La demo se instala como **Kadai Demo** (`com.example.kadai.demo`). Pulsa **Alex** en el inicio de sesión y prueba **Grupos → Unirse** con `Mu6cXe3pRf`. Consulta el [guion y las cuentas](documentacion/DEMO.md).

*(En PowerShell, los flags con punto como `"-Pkadai.demo=true"` deben ir entre comillas.)*

### Preparar la distribución de Kadai 1.2

El paquete conectado es `com.example.kadai` (`versionCode` 3). Usa **Continuar con Google** o correo y contraseña. El primer acceso crea el perfil. Los accesos posteriores conservan el nombre, la foto y la racha. La demo tiene usuarios locales y no abre el selector de cuentas.

Con JDK 21, ejecuta desde la raíz del proyecto.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintRelease bundleRelease --console=plain
```

La variante `release` aplica R8, exige conexiones cifradas y queda deshabilitada al activar la demo o los emuladores. El archivo `app/build/outputs/bundle/release/app-release.aab` se genera **sin firmar**. Antes de distribuirlo en Google Play, completa estos pasos.

1. Genera el paquete firmado desde Android Studio con la clave de subida del equipo. Mantén el almacén de claves y las contraseñas fuera de Git.
2. En la configuración de Firebase para la app Android, registra la huella SHA-1 del certificado que firma las instalaciones. Con Play App Signing, usa el certificado de firma de la aplicación que muestra Play Console. Para probar una APK local, registra también la huella de su certificado si es distinta.
3. Comprueba en Firebase Authentication que Google esté habilitado y descarga el `google-services.json` actualizado si cambia la configuración OAuth. Recompila y verifica en una pista interna el acceso, la cancelación, el cierre y el cambio de cuenta. Prueba invitaciones y avisos entre dos usuarios reales.
4. Revisa la ficha, los permisos, la declaración de datos y la política de privacidad antes del envío. Conserva el `mapping.txt` de la compilación distribuida para interpretar informes de errores.

Consulta las guías de [autenticación de Google con Firebase](https://firebase.google.com/docs/auth/android/google-signin) y [firma de aplicaciones Android](https://developer.android.com/studio/publish/app-signing).

### Backend (opcional, ya desplegado)

```powershell
cd functions
python -m venv venv
.\venv\Scripts\pip install -r requirements.txt -r requirements-dev.txt
cd ..
firebase deploy --only firestore:rules,storage,functions
```

Emulador local (Auth 9099, Firestore 8085, Functions 5001, Storage 9199, UI 4000):

```powershell
firebase emulators:start --only auth,firestore,functions,storage
```

## Pruebas

```powershell
.\gradlew.bat testDebugUnitTest --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
functions\venv\Scripts\python.exe -m pytest functions\tests -q
firebase emulators:exec --only firestore --project demo-kadai-rules "functions\venv\Scripts\python.exe -m pytest functions/tests/test_security_rules.py -q"
```

Resultados verificados en la versión de entrega (`v1.1.0`, 15 de diciembre de 2026):
- **43 tests unitarios** (`testDebugUnitTest`): todos pasan.
- **5 tests de interfaz Compose** (+1 de plantilla; `connectedDebugAndroidTest` en emulador API 36): todos pasan.
- **23 tests de backend** (13 reglas de negocio + 10 reglas de seguridad Firestore en emulador): todos pasan.

Inventario completo de pruebas y recorrido manual de extremo a extremo: [`documentacion/PRUEBAS.md`](documentacion/PRUEBAS.md).

## Versión entregada

La entrega académica corresponde a la etiqueta **`v1.1.0`** sobre la rama `master` (`versionName` 1.1, `versionCode` 2). La versión anterior, `v1.0.0`, se conserva como referencia.

## Servicios, recursos y licencias

- **Firebase** (Google): Authentication, Firestore, Storage, Cloud Messaging y Cloud Functions (plan Blaze, necesario para las funciones programadas). No se incluyen claves privadas ni cuentas de servicio en el repositorio.
- Librerías de AndroidX, Jetpack Compose, Material Components y Media3: Apache 2.0. Coil: Apache 2.0. `firebase_functions` / `firebase_admin`: Apache 2.0.
- Iconos: Material Symbols (Apache 2.0). El logotipo de Google del botón de acceso sigue las directrices de marca de Google Sign-In. El logotipo de KADAI es propio.

## Documentación

| Documento | Contenido |
|---|---|
| [`documentacion/proyect_description.md`](documentacion/proyect_description.md) | Requisitos, reglas de negocio y modelo conceptual |
| [`documentacion/DEFENSA.md`](documentacion/DEFENSA.md) | Guía técnica para la defensa: arquitectura, datos, backend, decisiones, demo y preguntas |
| [`documentacion/arquitectura_kadai.html`](documentacion/arquitectura_kadai.html) | Diagrama interactivo de la arquitectura, el ciclo del reto y las notificaciones |
| [`documentacion/memoria/memoria_kadai.html`](documentacion/memoria/memoria_kadai.html) | Fuente de la memoria entregada en PDF |
| [`documentacion/PRUEBAS.md`](documentacion/PRUEBAS.md) | Plan y resultados de pruebas |
| [`documentacion/Pantallas_y_Tareas.md`](documentacion/Pantallas_y_Tareas.md) | Catálogo de tareas del proyecto |
| [`documentacion/Reparto.md`](documentacion/Reparto.md) | Reparto y estado de las tareas |
| [`documentacion/LEEME_EQUIPO.md`](documentacion/LEEME_EQUIPO.md) | Guía de puesta en marcha del equipo |

## Uso de IA generativa

Se ha utilizado IA generativa (Claude Code y Gemini en el entorno de desarrollo) como apoyo en la integración de ramas, la implementación de los adaptadores de Firebase, las Cloud Functions, las reglas de seguridad, la actualización de pruebas, la depuración y la documentación. Todo el código y la documentación generada han sido revisados manualmente, compilados y verificados mediante las suites automáticas (unitarias, Compose UI y emulador de Firestore) y el recorrido en emulador. El detalle está en [`documentacion/DEFENSA.md`](documentacion/DEFENSA.md#11-uso-de-ia-generativa).

En la revisión de la demo se utilizó Codex para diagnosticar las invitaciones, corregir la lectura de avisos y preparar datos de prueba. El [guion de demostración](documentacion/DEMO.md) recoge los casos que se pueden repetir en el dispositivo.
