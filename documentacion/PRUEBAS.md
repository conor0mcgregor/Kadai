# KADAI · Plan y resultados de pruebas

Cómo se ha verificado la aplicación, cómo repetir cada prueba y qué resultado dio. Última ejecución: **15 de diciembre de 2026**, versión de entrega `v1.1.0`.

## 1. Resumen de resultados

| Suite | Herramienta | Tests | Resultado |
|---|---|---|---|
| Unitarias de la app | JUnit 4 (`testDebugUnitTest`) | 43 | ✅ Todas pasan |
| Interfaz (Compose) | Compose UI Test en emulador API 36 (`connectedDebugAndroidTest`) | 5 (+1 de plantilla) | ✅ Todas pasan |
| Reglas de negocio del backend | pytest (`functions/tests/test_kadai_rules.py`) | 13 | ✅ Todas pasan |
| Reglas de seguridad de Firestore | pytest + emulador de Firestore (`functions/tests/test_security_rules.py`) | 10 | ✅ Todas pasan |
| Recorrido de extremo a extremo | App real contra Firebase Emulator Suite, dos usuarios | 1 recorrido completo (§4) | ✅ Correcto tras las correcciones de §6 |
| Funciones añadidas en 1.1 | Casos manuales en emulador (§5) | 10 casos | ✅ Correctos |
| Compilación | `assembleDebug` (normal, `-Pkadai.emulators=true`, `-Pkadai.demo=true`) | — | ✅ |

## 2. Cómo ejecutarlas

```powershell
# App: unitarias y compilación
.\gradlew.bat testDebugUnitTest assembleDebug

# App: interfaz (necesita un emulador o dispositivo conectado)
.\gradlew.bat connectedDebugAndroidTest

# Backend: reglas de negocio (sin emulador; las de seguridad se omiten solas)
functions\venv\Scripts\python.exe -m pytest functions\tests -q

# Backend: reglas de seguridad (arranca un emulador de Firestore temporal)
firebase emulators:exec --only firestore --project demo-kadai-rules "functions\venv\Scripts\python.exe -m pytest functions/tests/test_security_rules.py -q"
```

## 3. Inventario

### 3.1. Unitarias (`app/src/test`)

| Clase | Qué comprueba |
|---|---|
| `ScoreRulesTest` | Validez con el 50 % de votos emitidos y sin votos; `P_posicion`, `P_tiempo` y total; casos límite (posición 1, último, minutos parciales) |
| `ProofRulesTest` | Límites de foto, vídeo y duración (D-08); mensajes de error |
| `AuthValidationTest` | Correo, contraseña, confirmación y nombre de usuario |
| `GroupInviteCodesTest` | Códigos aleatorios de 10 caracteres con mayúsculas, minúsculas y números, sin caracteres ambiguos; independientes del nombre; normalización que conserva mayúsculas/minúsculas; reintentos ante colisiones |
| `BuildGroupRankingTest` | Orden del ranking incluyendo miembros sin puntos, empates que comparten posición e ids duplicados |
| `TimePresentationTest` | Cuenta atrás y tiempos relativos |
| `FakeRepositoriesTest` | Adaptadores en memoria: login, correo duplicado, voto propio rechazado, voto que sustituye al anterior, sustitución de prueba y unión/abandono de grupo |

### 3.2. Interfaz (`app/src/androidTest/.../ui/KadaiScreensTest.kt`)

| Test | Qué comprueba |
|---|---|
| `login_showsErrorAndForwardsActions` | El error se muestra y los botones llaman a sus callbacks |
| `groupProofs_ownProofHasNoVoteControls` | La prueba propia muestra el aviso y no tiene control de voto; la ajena expone `SwipeToVote` y la acción de accesibilidad "Votar válida" llega al ViewModel |
| `groupProofs_showsEmptyState` | Estado vacío cuando nadie ha entregado |
| `errorState_retries` | El estado de error ofrece reintentar |
| `bottomNav_showsBadgeAndNavigates` | Badge de avisos y navegación entre pestañas |

### 3.3. Backend

`test_kadai_rules.py`: validez, posición nunca negativa, rapidez por minutos completos, orden de resultados por hora de entrega, idempotencia del cálculo, hora de publicación dentro de la ventana 08:00–17:00 de Madrid, siguiente publicación al día siguiente, elección de reto evitando los recientes, rachas, recordatorio solo en las últimas horas y una única vez, mensaje de resultado personalizado y canal de Android asignado a cada tipo de aviso.

`test_security_rules.py`: perfiles solo con sesión; pruebas de grupo solo para miembros; prueba canónica privada; voto permitido a un miembro sobre prueba ajena con reto abierto; voto propio, voto con reto cerrado, voto con id distinto de `{proofId}_{uid}` y voto de no miembros rechazados; perfil ajeno no editable; `scores`, `admins` y `dailyChallenges` no escribibles desde el cliente.

## 4. Recorrido de extremo a extremo (Emulator Suite)

Entorno: emulador Android API 36, app compilada con `-Pkadai.emulators=true` y `firebase emulators:start --only auth,firestore,functions,storage`.

| # | Paso | Resultado esperado | Resultado |
|---|---|---|---|
| 1 | Registro del usuario A | Perfil creado en `users/{uid}` respetando las reglas | ✅ |
| 2 | Inicio sin grupos ni reto | Estados vacíos con acciones | ✅ |
| 3 | A como admin: *Publicar un reto ahora* | Se siembra el catálogo (25 retos) y se publica el reto del día con cuenta atrás; aviso "Nuevo reto" y badge | ✅ |
| 4 | A crea el grupo "Equipo Demo" (código `EQUIPO`) | Detalle del grupo; *Atrás* vuelve a la lista, no al formulario | ✅ |
| 5 | A sube una foto | Archivo en Storage, prueba canónica y copia en el grupo; detalle muestra la imagen | ✅ |
| 6 | Cerrar sesión | Vuelve al login sin cerrarse la app | ✅ |
| 7 | Registro del usuario B y unión con `equipo` (minúsculas) | Encuentra el grupo, se une, 2 miembros | ✅ |
| 8 | B vota positivo y reacciona 🔥 a la prueba de A | Contadores actualizados en tiempo real; la propia no es votable | ✅ |
| 9 | Triggers | `on_vote_created` y `on_reaction_created` crean los avisos de A | ✅ |
| 10 | A abre Avisos y toca la reacción | Navega al detalle de la prueba; *Marcar todo como leído* vacía el badge | ✅ |
| 11 | A guarda la prueba en favoritos | Aparece en Perfil → Favoritos | ✅ |
| 12 | A publica un reto nuevo | El anterior se cierra; ranking: A 203 pts (100 + 10 + 93), B 0 pts | ✅ |
| 13 | B borra su cuenta | `delete_account`: perfil, foto y cuenta eliminados; el grupo queda con 1 miembro | ✅ |

Las 3 funciones de trigger, `publish_now` y `delete_account` se ejecutaron sin errores en los registros del emulador. El recorrido se hizo con la versión 1.0, cuando el código de invitación se derivaba del nombre del grupo; en 1.1 los códigos son aleatorios y se comprueban en los casos M-05 y M-10.

## 5. Casos manuales de las funciones añadidas en 1.1

Entorno: emulador Android API 36 con la compilación de demostración (`-Pkadai.demo=true`) y navegación por gestos.

| ID | Condiciones | Acciones | Resultado esperado | Resultado |
|---|---|---|---|---|
| M-01 | Reto abierto, permiso de cámara concedido | *Subir mi prueba* → *Hacer foto* | Se abre la cámara de la app; no existe opción de galería | ✅ |
| M-02 | Igual, modo vídeo | Grabar más de 30 s | La grabación se detiene sola al llegar a 30 s | ✅ |
| M-03 | Foto recién hecha | Arrastrar el borde del marco, *Restablecer*, volver a recortar y *Usar foto* | *Restablecer* recupera la foto completa; se guarda solo la zona recortada | ✅ |
| M-04 | Vídeo recién grabado | Mover el marcador de inicio y *Usar vídeo* | El vídeo resultante contiene solo el tramo elegido (mínimo 1 s) | ✅ tras corregir la incidencia de §6 |
| M-05 | Administrador del grupo | Invitar → *Generar un código nuevo* | Código de 10 caracteres con mayúsculas, minúsculas y números; el anterior deja de funcionar | ✅ |
| M-06 | Cualquier pantalla | Ajustes → Apariencia → Claro / Oscuro / Sistema | El tema cambia al instante, también la barra de estado, y se recuerda al reiniciar | ✅ |
| M-07 | App abierta | Abrir la actividad con los datos de un aviso de resultados | Se abre el ranking del grupo | ✅ |
| M-08 | App cerrada, sin sesión | Abrir con los datos de un recordatorio e iniciar sesión | Tras el login se abre el reto del día | ✅ |
| M-09 | Permiso de cámara denegado | Abrir la cámara | Se explica por qué se necesita y se ofrece abrir los ajustes | ✅ |
| M-10 | Código inexistente | Unirse con un código inventado | Mensaje *No existe ningún grupo con el código …*; la app no se cierra | ✅ |

M-07 y M-08 se lanzan con `adb shell am start` y los mismos extras que envía FCM. **Pendiente:** comprobar la llegada de un push real a la barra de notificaciones en un dispositivo físico con el backend desplegado.

## 6. Incidencias encontradas y corregidas

| Incidencia | Causa | Corrección (commit) |
|---|---|---|
| Toda escritura en grupos denegada | `$(ruta)` con barras en las reglas genera un solo segmento | Rutas segmento a segmento (`fix(firebase)`) |
| Texto técnico `PERMISSION_DENIED` en pantalla | Se mostraba `exception.message` | `Throwable.userMessage()` (`fix(ui)`) |
| *Atrás* tras crear/unirse reabría el formulario | Formulario en la pila | `popUpTo(..., inclusive = true)` (`fix(ui)`) |
| La app se cerraba al cerrar sesión | Listener rechazado por las reglas sin `catch` | `snapshotFlow` termina en silencio tras cerrar sesión y `.catch` en los ViewModels (`fix(firebase)`, `fix(ui)`) |
| Votar/reaccionar con error cerraba la app | Acciones sin manejo de errores | `runAction` + `KadaiActionError` (`fix(ui)`) |
| El código de invitación perdía letras | Se pasaba a mayúsculas en cada pulsación y el teclado se desincronizaba | Se normaliza al buscar (`fix(ui)`) |
| Doble margen superior | `Scaffold` y `statusBarsPadding()` sumaban el inset | `consumeWindowInsets` (`fix(ui)`, T-13) |
| El permiso de notificaciones se pedía en cada vuelta a Inicio | Estado guardado dentro de la pantalla | Estado elevado a `KadaiApp` (`fix(app)`) |
| "1 pruebas guardadas" | Plural fijo | Singular/plural (`fix(ui)`) |
| La foto de perfil quedaba en Storage al borrar la cuenta | `delete_account` no borraba archivos | `delete_user_files` (`fix(functions)`) |
| Al recortar un vídeo, arrastrar el marcador de inicio descartaba el vídeo | El marcador queda junto al borde, en la zona del gesto *Atrás* de Android | `systemGestureExclusion()` en el control de recorte (`fix(proofs)`) |

## 7. Cuentas de prueba

Solo existen en el **emulador local** (se pierden al pararlo); no son cuentas del proyecto real.

| Uso | Correo | Contraseña |
|---|---|---|
| Emulador · usuario A (convertirlo en admin creando `admins/{uid}` en la UI del emulador, `http://127.0.0.1:4000`) | `tester1@kadai.test` | `emulador123` |
| Emulador · usuario B | `tester2@kadai.test` | `emulador123` |
| Compilación demo (`-Pkadai.demo=true`, datos en memoria) | `alex@kadai.app` | `kadai123` |

En el proyecto real cada integrante usa su propia cuenta; para ser administrador de la app hay que crear `admins/{uid}` desde la consola de Firebase.
