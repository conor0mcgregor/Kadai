# Kadai Demo

## Preparar el dispositivo

Instala la APK de demostración y abre **Kadai Demo**. El paquete `com.example.kadai.demo` puede convivir con la aplicación conectada a Firebase. Las cuentas y las imágenes de ejemplo se incluyen en la demo. No necesitas conexión ni configurar Google.

Para generar la APK desde la raíz del proyecto con JDK 21 y Android SDK 36, ejecuta en PowerShell.

```powershell
.\gradlew.bat assembleDebug "-Pkadai.demo=true" --console=plain
```

La APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. Copia el archivo si vas a compilar después la versión normal, que utiliza esa misma ruta.

## Recorrido de cinco minutos

1. Pulsa **Alex** bajo el formulario de acceso. En Inicio verás el reto **Encuentra tres colores**, tres grupos y las entregas de tus amigos.
2. En **Avisos**, pulsa el icono de doble marca de una tarjeta. El contador baja de tres a dos sin salir de la lista. Pulsa **Marcar todo como leído** y comprueba que aparece **Todo leído** y desaparece la insignia inferior.
3. En **Grupos → Unirse**, introduce `Mu6cXe3pRf` y pulsa **Buscar grupo → Unirme a Músicos**. Vuelve a buscar el mismo código para mostrar cómo se impide el alta duplicada. El código distingue mayúsculas y minúsculas.
4. Abre **Pandilla → Ver pruebas del grupo**. Vota la foto de María y cambia tu voto. En el detalle puedes reaccionar y guardarla como favorita. Compara los votos de Pandilla con los de Uni 2024.
5. En el reto de hoy, captura una foto si el dispositivo tiene cámara. Autoriza el acceso, revisa el recorte y envíala. Tu propia prueba no admite tu voto. Si no hay cámara, puedes continuar con las tres entregas precargadas.
6. Abre **Perfil → Mi galería** y **Favoritos**. Vuelve a **Perfil → Administrar catálogo de retos** y pulsa **Publicar un reto ahora (demo)** una vez. Hazlo al final, porque cierra la votación, calcula los resultados por grupo y abre un nuevo reto.
7. Vuelve a **Pandilla → Historial** y consulta los puntos. Compara el ranking y el nuevo aviso del reto.

## Cambiar de cuenta

En **Perfil → Ajustes de la cuenta → Cerrar sesión**, elige otra cuenta. El cambio conserva los datos mientras el proceso siga abierto. Para probar una invitación creada en directo, crea un grupo con Alex, copia su código y entra con María en la misma instalación.

| Acceso directo | Correo | Papel al comenzar |
|---|---|---|
| Alex | alex@kadai.app | Administra Pandilla y el catálogo global |
| María | maria@kadai.app | Participa en Pandilla, Uni 2024 y Músicos |
| Carlos | carlos@kadai.app | Administra Uni 2024 |
| Sara | sara@kadai.app | Administra Músicos |
| Jorge | jorge@kadai.app | Administra Curro Squad |

Todas las cuentas de ejemplo aceptan `kadai123` en el formulario de la demo. La sesión y las acciones se guardan en memoria en un solo dispositivo. Para repetir el recorrido, fuerza la detención de **Kadai Demo** en Android y vuelve a abrirla. Los ajustes locales de apariencia se conservan.

El modo local simula la publicación y el cierre. Los avisos se muestran dentro de la aplicación. La sincronización entre móviles, los correos de recuperación y las notificaciones push requieren la versión conectada a Firebase.
