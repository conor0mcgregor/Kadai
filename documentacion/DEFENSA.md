# KADAI · Guía técnica para la defensa

Documento de estudio para el equipo: explica **qué hace la aplicación, cómo está construida y por qué**, con referencias al código para poder responder a cualquier pregunta de la defensa. Complementa a `proyect_description.md` (requisitos) y `PRUEBAS.md` (verificación).

**Índice**

1. [Resumen en un minuto](#1-resumen-en-un-minuto)
2. [Arquitectura](#2-arquitectura)
3. [Navegación (T-15)](#3-navegación-t-15)
4. [Datos y Firebase](#4-datos-y-firebase)
5. [Backend: Cloud Functions](#5-backend-cloud-functions)
6. [Seguridad](#6-seguridad)
7. [Flujos clave paso a paso](#7-flujos-clave-paso-a-paso)
8. [Decisiones de diseño (D-01 … D-10)](#8-decisiones-de-diseño-d-01--d-10)
9. [Pruebas](#9-pruebas)
10. [Guion de la demostración](#10-guion-de-la-demostración)
11. [Uso de IA generativa](#11-uso-de-ia-generativa)
12. [Preguntas probables y respuestas](#12-preguntas-probables-y-respuestas)
13. [Limitaciones y trabajo futuro](#13-limitaciones-y-trabajo-futuro)

---

## 1. Resumen en un minuto

- **Qué es**: retos diarios entre grupos privados de amigos. Un reto global al día → cada uno sube una prueba (foto/vídeo) → el grupo vota → al publicarse el siguiente reto se cierra el anterior y se reparten puntos → ranking acumulativo por grupo.
- **Público**: grupos de amigos, compañeros de clase o de trabajo que quieren una dinámica diaria y ligera.
- **Cómo está hecha**: Android nativo con Kotlin y Jetpack Compose, una sola `MainActivity`, arquitectura hexagonal (dominio puro + puertos + adaptadores) y Firebase como backend (Auth, Firestore, Storage, Cloud Messaging) con **Cloud Functions en Python** para lo que el cliente no debe decidir: publicar, cerrar y puntuar.
- **Garantías**: las reglas de Firestore y Storage imponen membresía, voto único, prohibición de votarse a uno mismo y escrituras solo con el reto abierto; los puntos solo los escribe el backend.

## 2. Arquitectura

### 2.1. Capas

```mermaid
flowchart LR
    subgraph UI["ui/ (Compose)"]
        R[XxxRoute] --> S[XxxScreen]
        R --> VM[XxxViewModel<br/>StateFlow&lt;UiState&gt;]
    end
    subgraph DOMAIN["domain/ (Kotlin puro)"]
        M[model/]
        P[repository/ · puertos]
        U[usecase/ · reglas]
    end
    subgraph DATA["data/ (adaptadores)"]
        F[firebase/ · Firebase*Repository]
        K[repository/ · Fake*Repository + mock/]
    end
    DI[di/AppContainer] --> F
    DI --> K
    VM --> P
    VM --> U
    F -.implementa.-> P
    K -.implementa.-> P
```

| Paquete | Responsabilidad | Depende de |
|---|---|---|
| `app/` | `MainActivity`, `KadaiApplication`, `KadaiApp` (Scaffold + NavHost + barra inferior), `KadaiShellViewModel` (badge de avisos) | `ui`, `di` |
| `ui/` | Pantallas (`XxxRoute` + `XxxScreen`), ViewModels, `UiState`, componentes y tema | `domain`, `di` (solo a través de `KadaiViewModel`) |
| `domain/model` | Entidades: `User`, `Group`, `Membership`, `Challenge`, `DailyChallenge`, `Proof`, `Vote`, `Reaction`, `GroupValidation`, `Score`, `Favorite`, `Notification` | nada |
| `domain/repository` | Puertos: `AuthRepository`, `UserRepository`, `GroupRepository`, `ChallengeRepository`, `ProofRepository`, `RankingRepository`, `NotificationRepository`, `PreferencesRepository` | `model` |
| `domain/usecase` | Reglas puras: `ScoreRules`, `ProofRules`, `AuthValidation`, `GroupInviteCodes`, `BuildGroupRanking`, `TimePresentation` | `model` |
| `data/firebase` | Adaptadores reales (Firestore, Auth, Storage, FCM) | `domain`, Firebase |
| `data/repository` + `data/mock` | Adaptadores en memoria con `StateFlow` | `domain` |
| `di/` | `AppContainer`: decide qué adaptadores usar (Firebase, emulador o demo) | todo lo anterior |

**Reglas de dependencia** (comprobables con un `grep`): `domain` no importa Android ni Firebase; la UI nunca importa `Fake*`, `MockData` ni `data.firebase`; solo `AppContainer` crea implementaciones.

**¿Por qué hexagonal?** El proyecto se desarrolló primero con repositorios falsos para que todo el equipo pudiera trabajar en pantallas en paralelo sin backend. Al integrar Firebase solo se añadieron adaptadores en `data/firebase` y se cambió `AppContainer`: ninguna pantalla ni regla de dominio tuvo que reescribirse. La misma idea permite hoy tres modos de ejecución con un flag de Gradle (Firebase real, emuladores, demo sin red).

**¿Por qué inyección manual y no Hilt?** El grafo es pequeño (7 repositorios + almacenamiento + push) y un contenedor manual se entiende en una lectura. Hilt añadiría procesamiento de anotaciones y conceptos sin aportar nada medible en este tamaño (AGENTS.md: "no crear abstracciones sin necesidad real").

### 2.2. Patrón de pantalla

Cada pantalla sigue el mismo patrón (ejemplo: `ui/screens/proof/GroupProofsScreen.kt`):

- `GroupProofsRoute`: obtiene el `ViewModel` (con `KadaiViewModelFactory` cuando necesita argumentos) y recoge el estado con `collectAsStateWithLifecycle()`.
- `GroupProofsScreen`: composable **sin lógica de negocio**; recibe `UiState` y callbacks. Tiene `@Preview` con datos de ejemplo.
- `GroupProofsViewModel`: combina flujos de repositorios (`combine`, `flatMapLatest`) y expone `StateFlow<GroupProofsUiState>`.
- Estados explícitos: `isLoading`, `error` (pantalla de error con *Reintentar*), lista vacía (estado vacío) y contenido. Los fallos de una acción puntual (votar, reaccionar, guardar) usan `actionError` y se muestran con `KadaiActionError` sin ocultar el contenido.

### 2.3. Asincronía y errores

- Todo el I/O es `suspend` o `Flow`; los ViewModels lanzan en `viewModelScope` y nada bloquea el hilo principal.
- Firestore se observa en tiempo real con `snapshotFlow()` (`data/firebase/FirestoreSupport.kt`), un `callbackFlow` que elimina el listener al cancelarse. Si las reglas rechazan un listener **porque el usuario acaba de cerrar sesión**, el flujo termina sin error (antes provocaba un cierre de la app).
- Los ViewModels capturan los errores de los flujos con `.catch` y los de las acciones con `runCatching`. `Throwable.userMessage()` (`ui/base/UserMessages.kt`) traduce excepciones a mensajes en español: errores de autenticación, validaciones del dominio, falta de red; nunca se muestra el texto técnico del backend.

## 3. Navegación (T-15)

Rutas centralizadas en `ui/navigation/Routes.kt`; grafo en `ui/navigation/KadaiNavHost.kt`. La barra inferior (`KadaiBottomNav`) solo aparece en las 4 pestañas (`home`, `groups`, `notifications`, `profile`) y el botón central abre el reto de hoy.

```mermaid
flowchart TD
    SPLASH[splash] -->|sesión| HOME
    SPLASH -->|sin sesión| LOGIN
    LOGIN --> REGISTER[register] --> HOME
    LOGIN --> FORGOT[forgot_password]
    LOGIN --> HOME[home]

    HOME --> GD[group_detail/id]
    HOME --> CD[challenge_detail/dailyId]
    HOME --> GROUPS[groups]
    HOME --> CG[create_group]

    GROUPS --> GD
    GROUPS --> CG -->|creado · se quita del back stack| GD
    GROUPS --> JG[join_group] -->|unido · se quita del back stack| GD

    GD --> MM[manage_members/id]
    GD --> INV[invite/id]
    GD --> RK[ranking/id]
    GD --> CH[challenge_history/id]
    GD --> GP[group_proofs/id]
    GD --> UG[user_gallery/userId]

    TODAY[challenge_today · botón central] --> CD
    CD --> SP[submit_proof]
    CD --> GP
    CD --> PC[propose_challenge]
    CD --> CH
    CD --> PD
    GP --> PD[proof_detail/proofId?groupId]

    PROFILE[profile] --> EP[edit_profile]
    PROFILE --> MG[my_gallery] --> PD
    PROFILE --> FAV[favorites] --> PD
    PROFILE --> NOTIF[notifications]
    PROFILE --> SET[settings] -->|cerrar sesión / borrar cuenta| LOGIN
    PROFILE --> PC
    PROFILE --> ADM[admin_challenges · solo admins]
    PROFILE --> GD
    UG --> PD

    NOTIF -->|según el tipo| CD
    NOTIF --> PD
    NOTIF --> GD
```

Detalles que conviene saber explicar:

- **Login/registro → Home** limpia la pila de autenticación (`navigateToHomeClearingAuth`): *Atrás* desde Home no vuelve al login.
- **Cerrar sesión** navega a `login` con `popUpTo(graph.id) { inclusive = true }`.
- **Crear/unirse a un grupo** abre el detalle y elimina la pantalla del formulario de la pila (`popUpTo(...) { inclusive = true }`), para que *Atrás* no la reabra.
- Las pestañas usan `saveState`/`restoreState` para conservar su scroll.
- Las notificaciones calculan su destino con `Notification.target()` (`ui/screens/notifications/NotificationsViewModel.kt`): nuevo reto → detalle del reto; voto/reacción/prueba → detalle de la prueba; resultados → grupo.

## 4. Datos y Firebase

### 4.1. Modelo de Firestore

| Ruta | Contenido | Quién escribe |
|---|---|---|
| `users/{uid}` | Perfil público (`username`, `photoUrl`, `streak`, `lastStreakDailyId`…) | Su dueño (perfil) y el backend (racha) |
| `users/{uid}/favorites/{proofId}` | Favoritos | Dueño |
| `users/{uid}/notifications/{id}` | Avisos dentro de la app | Backend (el dueño solo marca `readAt`) |
| `users/{uid}/devices/{token}` | Tokens FCM | Dueño |
| `admins/{uid}` | Administradores de la app | Solo consola/backend |
| `inviteCodes/{CODE}` | Código → `groupId` (búsqueda por código sin listar grupos) | Admin del grupo |
| `groups/{gid}` | Grupo con `memberIds` y `memberCount` | Miembros con reglas por campo |
| `groups/{gid}/members/{uid}` | Rol y estado del miembro | Cada uno se une a sí mismo; el admin expulsa |
| `groups/{gid}/proofs/{proofId}` | **Copia** de la prueba para ese grupo | Autor, con reto abierto |
| `groups/{gid}/proofs/{pid}/reactions/{uid}_{TYPE}` | Reacciones | Miembros |
| `groups/{gid}/votes/{proofId}_{uid}` | Voto (id determinista = voto único) | Miembros, con reto abierto |
| `groups/{gid}/validations/{proofId}` | Resultado de la votación | **Solo backend** |
| `groups/{gid}/scores/{dailyId}_{uid}` | Puntos de un reto | **Solo backend** |
| `proofs/{dailyId}_{uid}` | Prueba **canónica**, privada del autor | Autor |
| `challenges/{id}` | Catálogo de retos y propuestas | Usuarios proponen; admins aprueban |
| `dailyChallenges/{AAAA-MM-DD[-N]}` | Publicación diaria (`status`, `publishedAt`, `closesAt`) | **Solo backend** |
| `config/schedule` | Próxima hora de publicación | **Solo backend** |

**¿Por qué una copia por grupo?** La votación, las reacciones y la validez son **independientes por grupo** (requisito del documento: un usuario puede puntuar en un grupo y no en otro). Copiar la prueba a `groups/{gid}/proofs` permite que las reglas comprueben la membresía con una sola lectura del grupo y que cada grupo vote sin ver datos de los demás. La entrega escribe la copia canónica y todas las copias en **un único batch** (`FirebaseProofRepository.submitProof`): o se guardan todas o ninguna.

**¿Por qué ids deterministas?** `proofs/{dailyId}_{uid}`, `votes/{proofId}_{uid}`, `scores/{dailyId}_{uid}`: garantizan unicidad sin transacciones y hacen idempotente el cierre (repetirlo sobrescribe los mismos documentos).

### 4.2. Storage

| Ruta | Límite | Condición |
|---|---|---|
| `proofs/{dailyId}/{uid}/…` | Foto ≤ 10 MB, vídeo ≤ 50 MB | Sube solo el autor y **solo con el reto abierto** (las reglas de Storage consultan Firestore) |
| `users/{uid}/avatar/…` | Imagen ≤ 5 MB | Sube su dueño |
| `groups/{gid}/cover/…` | Imagen ≤ 5 MB | Sube el admin del grupo |

Los miembros ven los archivos mediante la URL de descarga (con token) guardada en Firestore, que solo obtiene quien puede leer el documento. La duración del vídeo (≤ 30 s) se valida en el cliente (`ProofRules.proofMediaError`) antes de subir, porque Storage no puede leer metadatos del contenido.

### 4.3. Tiempo real y marcas de tiempo

- Las pantallas observan Firestore en vivo: si un compañero vota, el contador cambia sin recargar.
- Las marcas de tiempo se escriben con `serverTimestamp()` y las reglas exigen `== request.time`: el cliente no puede adelantar su hora de entrega para ganar puntos de rapidez.

### 4.4. Modos de ejecución (`AppContainer`)

| Flag de Gradle | Adaptadores |
|---|---|
| *(ninguno)* | Firebase real (`kodai-pamn`) |
| `-Pkadai.emulators=true` | Firebase en el Emulator Suite local (`10.0.2.2`; tráfico sin TLS permitido solo a esa IP en `network_security_config.xml`) |
| `-Pkadai.demo=true` | `Fake*Repository` + `MockData` (sin red) |

## 5. Backend: Cloud Functions

Código en `functions/` (Python 3.14, región `europe-west1`). Las reglas de negocio puras están en `functions/kadai_rules.py` (sin Firebase, probadas con pytest) y replican `domain/usecase/ScoreRules.kt` de la app.

| Función | Tipo | Qué hace |
|---|---|---|
| `daily_scheduler` | Programada, cada 5 min (Europe/Madrid) | Si ha llegado `config/schedule.nextPublishAt`, publica el reto. Reclama la publicación en una **transacción** que mueve primero la siguiente hora, así dos ejecuciones simultáneas no publican dos veces En cada pasada envía también el **recordatorio** de cierre (2 h antes, una sola vez gracias a `reminderSentAt`) a quien aún no ha entregado |
| `publish_now` | Callable (solo admins) | Publicación manual para la demo |
| `delete_account` | Callable | Borra el perfil (con favoritos, avisos y dispositivos), las pruebas canónicas, la foto de perfil y la cuenta de Auth; marca sus membresías como inactivas y cede la administración de sus grupos. Conserva el historial compartido de los grupos (pruebas, votos y puntos) |
| `on_group_proof_created` | Trigger Firestore | Avisa a los miembros del grupo de una nueva prueba |
| `on_vote_created` | Trigger Firestore | Avisa al autor de que han votado su prueba |
| `on_reaction_created` | Trigger Firestore | Avisa al autor de una reacción |
| `on_member_joined` | Trigger Firestore | Avisa a los miembros de que alguien se ha unido al grupo |

**Publicar** (`publish_daily`): siembra el catálogo si está vacío, elige un reto aprobado evitando los recientes, **cierra el reto abierto** y crea `dailyChallenges/{fecha}` con `closesAt` = la siguiente hora aleatoria (el periodo de un reto termina cuando se publica el siguiente, doc §5.1). Avisa por la colección de notificaciones y por FCM (tema `daily-challenge`).

**Cerrar** (`close_daily` → `close_group`):

1. Marca el reto `CLOSED`: desde ese instante las reglas rechazan entregas y votos.
2. Para cada grupo activo con pruebas: cuenta votos, calcula validez, posiciones y puntos con `calculate_group_results` y escribe `validations` y `scores` en un batch.
3. Actualiza rachas (`lastStreakDailyId` evita sumar dos veces).
4. Notifica "Resultados en …" con id determinista.

**Idempotencia**: todos los documentos de salida tienen id determinista y las notificaciones se crean con `create()` (falla si ya existen). Repetir el cierre produce exactamente el mismo estado.

**Notificaciones**: `notify()` escribe el aviso en `users/{uid}/notifications` y, si hay tokens, envía push. En el emulador el push se desactiva (`PUSH_ENABLED`). Cada aviso lleva un tipo y el destino (reto, prueba, grupo o ranking). En la app, `KadaiMessagingService` lo muestra en uno de tres canales de Android, que el usuario puede silenciar por separado: `kadai_challenges` (*Retos diarios*: nuevo reto, recordatorio, resultados), `kadai_groups` (*Actividad de tus grupos*: nuevas pruebas y miembros) y `kadai_social` (*Reacciones y votos*, agrupados por prueba). Al tocarla, `MainActivity` recibe el destino y navega a la pantalla correspondiente; si no hay sesión, espera al login. `FirebasePushRegistration` guarda el token y se suscribe al tema diario.

## 6. Seguridad

Reglas en `firestore.rules` y `storage.rules` (desplegadas). Principios:

- **Mínimo privilegio**: cada colección declara `get`/`list`/`create`/`update`/`delete` por separado. Por ejemplo, `groups` se puede leer por id (para unirse con código), pero solo se pueden **listar** los grupos de los que eres miembro.
- **Validación de forma**: `keys().hasOnly(...)`, tipos y longitudes de texto en cada escritura.
- **Membresía**: pruebas, votos, reacciones, validaciones y puntos solo para miembros (`isMember(groupId)`).
- **Voto**: id `{proofId}_{uid}`, `userId == auth.uid`, prueba ajena y reto abierto.
- **Prueba canónica** privada del autor; solo se puede entregar con el reto abierto y con `storagePath` dentro de su carpeta.
- **Backend exclusivo**: `dailyChallenges`, `validations`, `scores`, `admins` y `config` no admiten escrituras del cliente.
- **Marcas de tiempo** del servidor obligatorias (`isNow`).
- Las rutas en las reglas se construyen **segmento a segmento** (`/groups/$(groupId)/proofs/$(proofId)`): interpolar una ruta con barras en un solo `$(...)` genera un único segmento y deniega todo (error encontrado y corregido en las pruebas E2E).

Estas propiedades están cubiertas por `functions/tests/test_security_rules.py` (sección 9).

**Datos del cliente**: `google-services.json` está en el repositorio porque es configuración pública; no hay cuentas de servicio ni claves privadas. El correo de un usuario solo es visible para él mismo.

## 7. Flujos clave paso a paso

**Entregar una prueba** (`SubmitProofViewModel` → `ProofRepository.submitProof`):
1. `ProofPicker` solo abre la cámara de la app (`ProofCamera`, CameraX): no hay selector de galería. El vídeo se corta solo a los 30 s. En `ProofReview` se recorta la foto o el tramo de vídeo y `ProofMediaEditor` genera el fichero final en la caché privada (Media3 Transformer para el vídeo). `proofMediaError` aplica los límites (D-08).
2. Se sube el fichero a `proofs/{dailyId}/{uid}/…` (Storage comprueba que el reto está abierto).
3. Batch: `proofs/{dailyId}_{uid}` + una copia en cada grupo del usuario, con `submittedAt`/`updatedAt` del servidor.
4. `on_group_proof_created` avisa a los miembros. Si se sustituye la prueba, `updatedAt` cambia y es la hora que cuenta para la posición (D-02).

**Votar** (`GroupProofsViewModel.vote`): escribe `groups/{gid}/votes/{proofId}_{uid}`; las reglas impiden votar la propia, votar dos veces con otro id y votar con el reto cerrado. `on_vote_created` avisa al autor.

**Unirse a un grupo**: se busca `inviteCodes/{código}` tal cual (10 caracteres aleatorios con mayúsculas, minúsculas y números, generados con `SecureRandom`; el admin puede regenerarlo y el anterior se borra), se lee el grupo por id y se escribe en batch `members/{uid}` + `memberIds`/`memberCount` (las reglas verifican con `getAfter` que solo te añades a ti mismo, que el código coincide y que el estado final del grupo es coherente).

**Cierre y ranking**: ver sección 5. El ranking (`BuildGroupRanking`) suma los `scores` de cada miembro.

## 8. Decisiones de diseño (D-01 … D-10)

| Id | Decisión tomada | Dónde está |
|---|---|---|
| D-01 | `N` en `P_posicion = 10 × (N − R)` = miembros **activos** del grupo al cierre (como mínimo el número de pruebas válidas, para no dar negativos) | `kadai_rules.calculate_group_results`, `ScoreRules.kt` |
| D-02 | La posición y la rapidez usan la hora de la **última versión** entregada antes del cierre (`updatedAt`) | `close_group` |
| D-03 | Válida con ≥ 50 % de votos positivos **sobre los emitidos**; sin votos, válida automáticamente | `is_proof_valid`, `ScoreRules.kt` |
| D-04 | Las posiciones definitivas se calculan **al cerrar** y solo entre pruebas válidas; desempate por id de prueba | `calculate_group_results` |
| D-05 | Un grupo sin pruebas no genera validaciones ni puntos; el cierre lo salta | `close_group` |
| D-06 | Zona horaria `Europe/Madrid`; ventana de publicación 08:00–17:00; `dailyId` = fecha de Madrid | `kadai_rules.py` |
| D-07 | El catálogo global lo administran los usuarios de `admins/{uid}` (alta por consola). Los usuarios proponen retos y los admins los aprueban o rechazan. La denuncia de contenido queda fuera del MVP (los grupos son privados y por invitación) | `AdminChallengesScreen`, reglas de `challenges` |
| D-08 | Foto ≤ 10 MB; vídeo ≤ 50 MB y ≤ 30 s; avatar y portada ≤ 5 MB | `ProofRules.kt`, `storage.rules` |
| D-09 | Las galerías solo las ven **miembros de grupos en común**: no hay perfiles públicos | `getUserProofsInGroup`, reglas de `groups/*/proofs` |
| D-10 | Contraste con el enunciado: tabla siguiente | — |

**D-10 · Requisitos del enunciado y cómo se cumplen**

| Requisito del enunciado | Cumplimiento |
|---|---|
| Aplicación funcional con recorrido completo | Registro → grupo → prueba → voto → cierre → ranking, verificado en el emulador (PRUEBAS.md §4) |
| Varias pantallas y navegación coherente | 27 rutas, barra inferior, gestión del back stack (sección 3) |
| Arquitectura que separe responsabilidades | Hexagonal / Clean (sección 2) |
| Estado, errores y carga | `UiState` con carga/error/vacío; `userMessage`; `KadaiActionError` |
| Datos justificados y persistencia remota | Firestore + Storage, modelo de la sección 4 |
| I/O sin bloquear la interfaz | Corrutinas y `Flow` en todos los repositorios |
| Pruebas documentadas | 43 tests unitarios, 5 de UI, 13 de reglas de negocio y 10 de reglas de seguridad + E2E + 10 casos manuales |
| Autenticación y BD (recomendado Firebase) | Firebase Auth (correo y Google) y Firestore |
| Funciones del dispositivo (opcional) | Galería de fotos/vídeos, reproductor de vídeo y notificaciones push |
| README con versiones e instrucciones | `README.md` |
| Sin credenciales en el repositorio | Solo configuración pública del cliente |
| Declarar el uso de IA | Sección 11 |

## 9. Pruebas

Resumen (detalle y cómo ejecutarlas en `PRUEBAS.md`):

| Nivel | Qué cubre | Dónde |
|---|---|---|
| Unitarias (43) | Puntuación, validez, límites multimedia, validación de formularios, códigos de invitación, ranking, formato de tiempos, repositorios falsos | `app/src/test` |
| UI con Compose (5) | Login con error y callbacks, voto propio bloqueado, estado vacío, reintento, barra inferior con badge | `app/src/androidTest` |
| Reglas de negocio del backend (13) | Validez, posición, rapidez, resultados de grupo, ventana de publicación, rachas, recordatorio, mensaje de resultados y canal de cada aviso | `functions/tests/test_kadai_rules.py` |
| Reglas de seguridad (10) | Privacidad, membresía, voto único, voto propio, reto cerrado, colecciones del backend | `functions/tests/test_security_rules.py` |
| Extremo a extremo | Recorrido completo con dos usuarios en el Emulator Suite | `PRUEBAS.md` §4 |
| Funciones de la versión 1.1 | Cámara, recorte, códigos, tema y apertura desde notificación (10 casos manuales) | `PRUEBAS.md` §5 |

Fallos reales encontrados gracias al E2E y corregidos: rutas de reglas mal interpoladas, texto técnico de errores en la UI, pila de navegación tras crear/unirse a un grupo, cierre de la app al cerrar sesión, código de invitación que perdía letras al escribirse, doble margen superior por los *insets* y el diálogo de permiso de notificaciones repetido.

## 10. Guion de la demostración

Preparación (antes de la sesión):
- Emulador o móvil con la app instalada y **dos cuentas** (A, administrador de la app, y B) en el mismo grupo.
- Permiso de cámara concedido (las pruebas se hacen en el momento con la cámara de la app).
- Plan B sin red: `.\gradlew.bat installDebug -Pkadai.demo=true` (cuenta `alex@kadai.app` · `kadai123`).

Recorrido (≈ 8 min):
1. **Login** con A → Inicio: grupos, reto del día con cuenta atrás, actividad.
2. **Grupo**: detalle, código de invitación, miembros, ranking.
3. **Reto del día** (botón central) → *Subir mi prueba* → *Hacer foto* → recortar → *Usar foto* → enviada. Mostrar que en el detalle aparece "Prueba enviada".
4. Cambiar a B → **Pruebas del grupo** → votar y reaccionar a la prueba de A. Enseñar que **la propia no se puede votar**.
5. Volver a A → **Avisos** con el voto y la reacción → tocar el aviso abre la prueba.
6. **Caso límite**: intentar unirse con un código inexistente (mensaje de error); o grabar un vídeo: se detiene solo a los 30 s y se recorta antes de enviarlo.
7. **Cierre**: Perfil → *Administrar catálogo* → *Publicar un reto ahora*: se cierra el anterior y el ranking muestra los puntos (100 + posición + rapidez).
8. Ajustes → cambiar entre tema claro y oscuro → cerrar sesión.

## 11. Uso de IA generativa

- **Herramientas**: Claude Code (Anthropic) y Gemini (Google Antigravity) en el entorno de desarrollo.
- **Para qué se usaron**: integrar las ramas del equipo, completar tareas pendientes de pantallas y transversales, implementar los adaptadores de Firebase, las Cloud Functions y las reglas de seguridad, actualizar las pruebas tras el rediseño UI, depurar con el Emulator Suite y redactar documentación.
- **Cómo se verificó**: compilación y tests en cada cambio (`testDebugUnitTest`, `connectedDebugAndroidTest`, `assembleDebug`), tests de reglas contra el emulador y recorrido E2E con dos usuarios. Los errores que aparecieron (listados en la sección 9) se diagnosticaron con `logcat`, los registros del emulador y las respuestas de las reglas, y se corrigieron con commits pequeños y descriptivos.
- **Responsabilidad**: el equipo ha revisado el código y comprende su funcionamiento para la defensa técnica; este documento resume esas decisiones.

## 12. Preguntas probables y respuestas

**¿Qué pasa si dos personas abren la app justo cuando toca publicar?**
Nada: la publicación no la hace la app, la hace `daily_scheduler` en el servidor, y la reclama en una transacción sobre `config/schedule`.

**¿Puede alguien hacer trampa con la hora de entrega?**
No. `submittedAt`/`updatedAt` deben ser `request.time` según las reglas, y la puntuación la calcula el backend.

**¿Puede un usuario votar dos veces o votarse a sí mismo?**
No: el id del voto es `{proofId}_{uid}` (un único documento) y las reglas comprueban que la prueba no es suya. Está probado en `test_security_rules.py`.

**¿Por qué Firestore y no Realtime Database o una API propia?**
Consultas por colección, listeners en tiempo real, reglas expresivas por documento, integración con Auth/Storage/Functions y modo sin conexión. Una API propia habría exigido servidor, autenticación y despliegue adicionales.

**¿Por qué Python en las funciones?**
Las reglas de negocio puras se prueban fácilmente con pytest y quedan separadas del SDK; Cloud Functions 2.ª generación soporta Python de forma nativa.

**¿Qué pasa si se cae la red?**
Firestore sirve la caché local y sincroniza al volver; las acciones que fallan muestran "Sin conexión…" con opción de reintentar.

**¿Cómo cambiaríais Firebase por otro backend?**
Escribiendo nuevos adaptadores de los 8 puertos de `domain/repository` y cambiando `AppContainer`. Es lo que ya hicimos al pasar de los `Fake` a Firebase.

**¿Por qué una copia de la prueba en cada grupo?**
Porque votos, validez y puntos son independientes por grupo y así las reglas pueden comprobar la membresía con una sola lectura (sección 4.1).

**¿Cómo se evita contar dos veces al cerrar?**
Ids deterministas y `create()` en notificaciones; las rachas guardan `lastStreakDailyId`.

**¿Dónde está el estado de cada pantalla?**
En su ViewModel, como `StateFlow<UiState>` inmutable; la composable solo lo pinta y emite eventos.

## 13. Limitaciones y trabajo futuro

- Verificar en el servidor que la prueba se capturó con la app (App Check y metadatos firmados): hoy la restricción de cámara solo se aplica en el cliente.
- Denuncia de contenido y moderación (D-07).
- Localización completa: ya están en `strings.xml` la marca, la navegación, los componentes compartidos, el inicio de sesión y el inicio (T-12); el resto de pantallas y los mensajes de los ViewModels siguen en Kotlin.
- App Check para limitar el acceso al backend a la app legítima.
- Paginación de historiales largos y compresión de vídeo antes de subirlo.
