# KADAI · Acepta el reto

Aplicación Android nativa para organizar **retos diarios entre grupos privados de amigos**. Cada día se publica un reto global a una hora aleatoria; los miembros suben una foto o un vídeo como prueba, el grupo vota si la prueba es válida y se calcula una puntuación que alimenta un **ranking acumulativo por grupo**.

Proyecto final de *Programación de Aplicaciones Móviles Nativas* (PAMN), ULPGC.

## Autores

| Integrante | Módulos principales |
|---|---|
| Oussama Ezzaim Driouch | Arquitectura base, navegación, inicio y reto diario, grupos y ranking, autenticación, integración con Firebase (Auth, Firestore, Storage, FCM), Cloud Functions, reglas de seguridad y pruebas |
| Nahom Arere | Perfil, edición de perfil, galerías, favoritos, notificaciones, administración del catálogo y ajustes |

El reparto detallado y su evolución están en [`documentacion/Reparto.md`](documentacion/Reparto.md).

## Objetivos

- Ofrecer un recorrido completo: registro, grupos, reto del día, entrega de pruebas, votación, cierre y ranking.
- Separar responsabilidades con una arquitectura hexagonal / Clean Architecture que permita cambiar el backend sin tocar la interfaz ni el dominio.
- Mover las reglas que no pueden quedar en manos del cliente (publicación, cierre, puntos) a un backend propio con reglas de seguridad verificadas.

## Funcionalidades

- **Cuenta**: registro, inicio de sesión con correo o Google, recuperación de contraseña, cierre de sesión y borrado de cuenta con todos sus datos.
- **Grupos privados**: crear con foto, unirse con un código de invitación, compartir el código, gestionar miembros (expulsar), abandonar y eliminar.
- **Reto diario**: publicación automática a una hora aleatoria entre las 08:00 y las 17:00 (hora de Madrid), con cuenta atrás hasta el cierre.
- **Pruebas**: foto (≤ 10 MB) o vídeo (≤ 50 MB y 30 s) desde la galería; se pueden sustituir mientras el reto está abierto; reproductor de vídeo integrado.
- **Votación**: un voto por usuario y prueba en cada grupo; nadie puede votar su propia prueba; una prueba es válida con al menos un 50 % de votos positivos (sin votos, válida).
- **Puntuación**: 100 por completar + 10 × (N − posición) + rapidez (100 − minutos desde la publicación), calculada al cerrar el reto.
- **Ranking e historial** por grupo, con puntos acumulados y retos pasados.
- **Social**: reacciones con emojis, favoritos, galería propia y de otros miembros, rachas.
- **Notificaciones** dentro de la app y push (nuevo reto, votos, reacciones, nuevas pruebas, resultados).
- **Administración**: catálogo de retos con propuestas de los usuarios (aprobar/rechazar) y publicación manual para la demo.

## Capturas

| Inicio de sesión | Inicio | Grupo |
|---|---|---|
| ![Login](documentacion/capturas/01_login.png) | ![Inicio](documentacion/capturas/02_inicio.png) | ![Grupo](documentacion/capturas/03_grupo.png) |

| Pruebas y votación | Ranking | Perfil |
|---|---|---|
| ![Pruebas](documentacion/capturas/04_pruebas_grupo.png) | ![Ranking](documentacion/capturas/05_ranking.png) | ![Perfil](documentacion/capturas/06_perfil.png) |

*(Capturas tomadas con la compilación de demostración `-Pkadai.demo=true`, que usa datos de ejemplo.)*

## Tecnologías

| Ámbito | Tecnología | Versión |
|---|---|---|
| Lenguaje | Kotlin | 2.3.21 |
| Build | Android Gradle Plugin 8.13.2 · Gradle 8.13 (wrapper) | — |
| SDK | `minSdk` 24 · `targetSdk` / `compileSdk` 36 | — |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3, Navigation Compose 2.8.3 | — |
| Estado | ViewModel + `StateFlow`, Lifecycle 2.9.4 | — |
| Multimedia | Coil 2.7.0 (+ `coil-video`), Media3 ExoPlayer 1.11.1 | — |
| Backend | Firebase BoM 35.2.0: Authentication, Cloud Firestore, Cloud Storage, Cloud Messaging, Cloud Functions | — |
| Login con Google | Credential Manager 1.6.0 + Google ID 1.2.1 | — |
| Funciones | Python 3.14, `firebase_functions` 0.5, región `europe-west1` | — |
| Pruebas | JUnit 4, Compose UI Test, pytest, Firebase Emulator Suite | — |

Herramientas necesarias: una versión de Android Studio compatible con AGP 8.13, con **JDK 21**, Node.js 20+ y Firebase CLI 15+ (solo para el backend), Python 3.14 (solo para las funciones).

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

1. Clonar el repositorio y abrirlo en Android Studio con JDK 21.
2. `app/google-services.json` del proyecto Firebase `kodai-pamn` ya está incluido (es configuración pública del cliente; la seguridad la imponen las reglas). Para usar otro proyecto, sustitúyelo por el tuyo.
3. Para el login con Google en tu equipo, añade la huella SHA-1 de tu clave de depuración en *Firebase Console → Configuración del proyecto → Tus apps*:
   ```powershell
   .\gradlew.bat signingReport
   ```
4. Compilar e instalar:

| Variante | Comando | Backend |
|---|---|---|
| Normal | `.\gradlew.bat installDebug` | Firebase real (`kodai-pamn`) |
| Emuladores | `.\gradlew.bat installDebug -Pkadai.emulators=true` | Firebase Emulator Suite en el PC (`10.0.2.2`) |
| Demo sin red | `.\gradlew.bat installDebug -Pkadai.demo=true` | Datos en memoria (`alex@kadai.app` · `kadai123`) |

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
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
functions\venv\Scripts\python.exe -m pytest functions\tests -q
firebase emulators:exec --only firestore --project demo-kadai-rules "functions\venv\Scripts\python.exe -m pytest functions/tests/test_security_rules.py -q"
```

Inventario de pruebas, resultados y recorrido manual de extremo a extremo: [`documentacion/PRUEBAS.md`](documentacion/PRUEBAS.md).

## Servicios, recursos y licencias

- **Firebase** (Google): Authentication, Firestore, Storage, Cloud Messaging y Cloud Functions (plan Blaze, necesario para las funciones programadas). No se incluyen claves privadas ni cuentas de servicio en el repositorio.
- Librerías de AndroidX, Jetpack Compose, Material Components y Media3: Apache 2.0. Coil: Apache 2.0. `firebase_functions` / `firebase_admin`: Apache 2.0.
- Iconos: Material Symbols (Apache 2.0). El logotipo de Google del botón de acceso sigue las directrices de marca de Google Sign-In. El logotipo de KADAI es propio.

## Documentación

| Documento | Contenido |
|---|---|
| [`documentacion/proyect_description.md`](documentacion/proyect_description.md) | Requisitos, reglas de negocio y modelo conceptual |
| [`documentacion/DEFENSA.md`](documentacion/DEFENSA.md) | Guía técnica para la defensa: arquitectura, datos, backend, decisiones, demo y preguntas |
| [`documentacion/PRUEBAS.md`](documentacion/PRUEBAS.md) | Plan y resultados de pruebas |
| [`documentacion/Pantallas_y_Tareas.md`](documentacion/Pantallas_y_Tareas.md) | Catálogo de tareas del proyecto |
| [`documentacion/Reparto.md`](documentacion/Reparto.md) | Reparto y estado de las tareas |
| [`documentacion/LEEME_EQUIPO.md`](documentacion/LEEME_EQUIPO.md) | Guía de puesta en marcha del equipo |

## Uso de IA generativa

Se ha usado IA generativa (Claude Code) como apoyo en la integración de ramas, la implementación de los adaptadores de Firebase, las Cloud Functions, las reglas de seguridad, la depuración y la documentación. Todo el código se ha revisado, probado con tests automáticos y con un recorrido completo en el emulador. El detalle está en [`documentacion/DEFENSA.md`](documentacion/DEFENSA.md#11-uso-de-ia-generativa).
