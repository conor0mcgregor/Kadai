# Kadai · Tablero de reparto de tareas

> **Lée antes:** `proyect_description.md` (qué hace la app) y `Pantallas_y_Tareas.md` (detalle de cada tarea: `P-xx` pantallas, `C-xx` componentes, `T-xx` técnicas, `D-xx` decisiones, `F-xx` Firebase).
>
> **Este archivo es el tablero oficial:** aquí se elige la tarea y se pone el nombre. **No hay reparto obligatorio**: coge lo que quieras de los módulos "POR ELEGIR" o especialízate en un módulo entero.
>
> ✅ **Estado final (14 de diciembre de 2026):** todas las tareas están hechas y Firebase está integrado. La versión de entrega (`v1.0.0`, en `development` y `master`) reúne el trabajo de todo el equipo. Arquitectura y decisiones en `DEFENSA.md`; pruebas en `PRUEBAS.md`.

---

## Cómo elegir tu tarea

1. Lee los dos archivos de arriba y este tablero.
2. Elige una o varias tareas de los módulos de abajo (o de "Tareas transversales").
3. **Escribe tu nombre** en la columna "Responsable" y cambia el estado a `En curso`.
4. Haz tu trabajo en una rama creada desde `development` (p. ej. `tu-nombre/P-03-registro`) y abre un PR a `development` cuando termine.
5. Al terminar, marca `Hecho` y pega el enlace del PR en la última columna.
6. Si tu pantalla necesita una ruta nueva, añádela en `Routes.kt` y `KadaiNavHost.kt` **avisando antes en el grupo** para que dos personas no editen lo mismo a la vez.

**Objetivo común:** terminar **todas las pantallas antes de integrar Firebase**.

---

## ✅ Ya está hecho (no elegir estas tareas)

| Tarea | Qué hay | Hecho por |
|---|---|---|
| T-01 | `MainActivity` limpio + `KadaiApp` con `Scaffold`, `NavHost` y barra inferior compartida | OSSAMA |
| T-03 | Dependencia `androidx.navigation.compose` añadida | OSSAMA |
| T-06 | Estructura por capas: `app/`, `ui/`, `domain/`, `data/`, `di/` | OSSAMA |
| T-07 | 12 modelos de dominio en `domain/model/` | OSSAMA |
| T-08 | 6 interfaces de repositorio en `domain/repository/` | OSSAMA |
| T-09 | **6 repositorios falsos + `MockData` + `AppContainer`** (funcionan sin Firebase) | OSSAMA |
| C-01 | `KadaiBottomNav.kt` (barra inferior extraída) | OSSAMA |
| — | Tema KADAI, `LoginScreen` y `HomeScreen` con diseño y datos de ejemplo | OSSAMA |
| T-02 | ✅ Completo: `Routes.kt` y `KadaiNavHost.kt` con todas las rutas de los módulos 3.2 y 3.3 | OSSAMA |

> Nota: en `Pantallas_y_Tareas.md` algunas de estas tareas siguen apareciendo como pendientes. **Manda este tablero** para el estado real.

---

## 🎯 Módulos para elegir

### 3.1. Autenticación — OSSAMA

| ID | Tarea | Responsable | Estado |
|---|---|---|---|
| P-01 | Splash / arranque | OSSAMA | ✅ Hecho |
| P-02 | Inicio de sesión (mejorar el existente: validación, iconos, conectar callbacks) | OSSAMA | ✅ Hecho |
| P-03 | Registro | OSSAMA | ✅ Hecho |
| P-04 | Recuperar contraseña | OSSAMA | ✅ Hecho |
| C-03 | Unificar campos de texto y toggle de contraseña | OSSAMA | ✅ Hecho |
| C-11 | Iconos/assets reales (logo, Google, ojo de contraseña) | OSSAMA | ✅ Hecho |

### 3.2. Inicio y reto diario — OSSAMA

| ID | Tarea | Responsable | Estado |
|---|---|---|---|
| P-05 | Home (adaptar: quitar datos hardcodeados y navegación interna) | OSSAMA | ✅ Hecho |
| P-06 | Detalle del reto | OSSAMA | ✅ Hecho |
| P-07 | Subir / sustituir prueba | OSSAMA | ✅ Hecho |
| P-08 | Pruebas del grupo (listado + votación) | OSSAMA | ✅ Hecho |
| P-09 | Detalle de prueba (multimedia, voto, reacciones, favorito) | OSSAMA | ✅ Hecho |
| P-16 | Historial de retos y resultados | OSSAMA | ✅ Hecho |
| P-23 | Proponer reto | OSSAMA | ✅ Hecho |
| C-10 | `ChallengeCard` (extraer de Home) | OSSAMA | ✅ Hecho |
| C-12 | `ProofPicker` (selector foto/vídeo) | OSSAMA | ✅ Hecho |

### 3.3. Grupos y ranking — OSSAMA

| ID | Tarea | Responsable | Estado |
|---|---|---|---|
| P-10 | Grupos (listado, crear, unirse por código) | OSSAMA | ✅ Hecho |
| P-11 | Crear grupo | OSSAMA | ✅ Hecho |
| P-12 | Detalle del grupo | OSSAMA | ✅ Hecho |
| P-13 | Invitar / unirse a grupo | OSSAMA | ✅ Hecho |
| P-14 | Gestionar miembros | OSSAMA | ✅ Hecho |
| P-15 | Ranking del grupo | OSSAMA | ✅ Hecho |
| C-08 | `GroupCard` / `MemberRow` | OSSAMA | ✅ Hecho |

### 3.4. Perfil, galerías y funcionalidades sociales — Nahom

| ID | Tarea | Responsable | Estado |
|---|---|---|---|
| P-17 | Perfil | Nahom | ✅ Hecho |
| P-18 | Editar perfil | Nahom | ✅ Hecho |
| P-19 | Galería personal | Nahom | ✅ Hecho |
| P-20 | Galería de otro usuario | Nahom | ✅ Hecho |
| P-21 | Favoritos | Nahom | ✅ Hecho |
| P-22 | Notificaciones | Nahom | ✅ Hecho |
| P-24 | Administrar catálogo de retos (admin de la app) | Nahom | ✅ Hecho |
| P-25 | Configuración / cuenta | Nahom | ✅ Hecho |
| C-09 | `VoteButtons` / `ReactionBar` | Nahom | ✅ Hecho |

---

## 🧩 Tareas transversales (también se pueden elegir)

| ID | Tarea | Responsable | Estado |
|---|---|---|---|
| T-04 | Añadir Coil (imágenes) y dependencias de ViewModel | OSSAMA | ✅ Hecho |
| T-10 | ViewModels + `UiState` por pantalla | OSSAMA, Nahom (cada uno en sus módulos) | ✅ Hecho |
| T-11 | Permisos en `AndroidManifest` (INTERNET, notificaciones; la galería usa el selector del sistema y no necesita permisos) | OSSAMA | ✅ Hecho |
| T-12 | Migrar textos a `strings.xml` (marca, navegación, componentes, Login e Inicio) | OSSAMA | ✅ Hecho |
| T-13 / T-14 | Insets del sistema y accesibilidad | OSSAMA | ✅ Hecho |
| T-15 | Mapa de navegación completo (`DEFENSA.md` §3) | OSSAMA | ✅ Hecho |
| C-02 / C-04 / C-05 / C-06 / C-07 | Botones, TopBar, tarjetas, carga de imágenes, estados carga/error/vacío | OSSAMA, Nahom | ✅ Hecho |
| D-01 … D-10 | Decisiones del documento (`DEFENSA.md` §8) | OSSAMA | ✅ Hecho |
| T-16 … T-19 | Pruebas unitarias, UI, reglas de seguridad, E2E y guion de demo (`PRUEBAS.md`, `DEFENSA.md` §10) | OSSAMA | ✅ Hecho |
| F-01 … F-08 | Firebase (proyecto, Firestore, Storage, Functions, FCM) | OSSAMA | ✅ Hecho y desplegado |

---

## 📌 Reglas para todos

- **Firebase integrado.** Los repositorios falsos siguen disponibles con `-Pkadai.demo=true` para desarrollar pantallas sin red; `AppContainer` decide qué implementación se usa.
- Cada pantalla debe funcionar **con datos de ejemplo** y exponer callbacks, sin llamar a Firebase directamente.
- Antes de marcar `Hecho`, revisa la lista "Definición de terminado" al final de `Pantallas_y_Tareas.md`.
- Si una tarea ya la tiene otra persona, **no la dupliques**: elige otra o pregunta.
- Si haces una pantalla de un módulo ajeno, escribe tu nombre en esa fila y avisa al responsable del módulo.
