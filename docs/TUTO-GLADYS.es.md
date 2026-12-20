# Guía: DomoWallDock con Gladys Assistant

<p align="center">
  <a href="TUTO-GLADYS.md"><img src="images/flags/fr.svg" width="32" alt="Français"></a>&nbsp;
  <a href="TUTO-GLADYS.en.md"><img src="images/flags/gb.svg" width="32" alt="English"></a>&nbsp;
  <a href="TUTO-GLADYS.de.md"><img src="images/flags/de.svg" width="32" alt="Deutsch"></a>&nbsp;
  <a href="TUTO-GLADYS.es.md"><img src="images/flags/es.svg" width="32" alt="Español"></a>
</p>

Esta guía convierte una tableta Android en un panel de pared para [Gladys Assistant](https://gladysassistant.com/): pantalla siempre lista, inicio de sesión automático, los sensores de la tableta en Gladys y una batería cuidada.

> Las direcciones y cuentas de las capturas (`192.168.1.20`, `tableta@ejemplo.es`…) son ejemplos: sustitúyelas por las tuyas.

---

## 1. Instalar la app

1. Descarga el APK (ver [Descarga](../README.es.md#descarga) en el README):
   - `DomoWallDock-x.y.z.apk` para Android 8 o más reciente;
   - `DomoWallDock-x.y.z-android7.apk` para una tableta con Android 7.
2. Abre el archivo en la tableta y permite la instalación desde este origen.
3. En el primer inicio, **los ajustes se abren solos**.

Más tarde, para volver a los ajustes: toca la pequeña asa **▲** (abajo a la derecha por defecto) para abrir el dock, luego **Ajustes**, y escribe el código de administrador (la tecla OK del teclado numérico confirma).

![El dock abierto en la pantalla principal](images/tuto-gladys/es/00-dock.png)

Los ajustes se dividen en cinco pestañas: **Conexiones**, **Generales**, **Servicios**, **Servicios HA** y **Apps del dock**. La barra superior también ofrece el **idioma de la app** (🌐: el de la tableta, o francés, inglés, alemán, español; la app se reinicia al guardar para aplicarlo), **Guardar** (guarda sin salir) y **Salir** (cierra los ajustes sin guardar).

![Barra superior de los ajustes](images/tuto-gladys/es/01-barre.png)

---

## 2. Conectarse a Gladys (pestaña «Conexiones»)

![Conexión a Gladys](images/tuto-gladys/es/02-connexion.png)

1. **Panel mostrado**: elige **Gladys Assistant**. Su columna se enmarca en azul. La columna de Home Assistant puede quedar vacía. Si Home Assistant también está configurado, el dock muestra un acceso **⇄** para pasar de uno a otro.
2. **Acceso**:
   - **Local**: la tableta se queda en casa y llega a Gladys por su dirección IP;
   - **Externo**: solo por una dirección de internet con `https://` (proxy inverso, túnel…);
   - **Ambos**: la app usa la dirección local cuando responde y, si no, la externa (una tableta que sale de casa).
3. **Dirección local**: HTTP (o HTTPS si tu Gladys lo usa), la **IP** de Gladys y el **puerto** (80 por defecto).
4. **Correo electrónico y contraseña** de una cuenta de Gladys: la tableta inicia sesión sola cuando aparece la página de inicio de sesión. Consejo: crea en Gladys una cuenta dedicada a la tableta, sin derechos de administración.
5. **Panel predeterminado** (opcional): la página que mostrar, por ejemplo `/dashboard/salon`: el campo ya empieza por `/dashboard/`, basta con añadir el nombre del panel (bórrelo para que Gladys elija). Marque **Bloquear** para que la tableta solo muestre esa página y marque **Pantalla completa** para añadir `?fullscreen=force` (Gladys sin menú ni botón de salida). Con el bloqueo, la sección **Otros paneles permitidos** deja accesibles otros paneles: toca **+** para añadir una línea (por ejemplo `/dashboard/cocina`), ✕ para quitarla.
6. Toca **Probar el inicio de sesión**: un ✅ por cada dirección configurada. Si no, el mensaje dice qué falla (servidor inaccesible, cuenta rechazada…).

> **Red**: si la tableta está en otra red Wi-Fi u otra VLAN que Gladys (red de objetos conectados, invitados…), tu cortafuegos debe dejarla llegar a Gladys (puerto 80, o el de tu Gladys) y, para el paso 5, al broker MQTT (puerto 1883).

---

## 3. Ajustes generales (pestaña «Generales»)

![Ajustes generales](images/tuto-gladys/es/03-communs.png)

- **Código de administrador** (mínimo 4 cifras): protege los ajustes.
- **Volver al panel** tras unos segundos sin tocar la pantalla, cuando hay otra app del dock abierta.
- **Zoom** del panel, posición del **asa del dock**, **direcciones permitidas**, inicio automático de la app.
- **Mantener la pantalla encendida** (marcado por defecto): desmarcado, la tableta entra en reposo tras el tiempo de Android (Ajustes > Pantalla > Suspensión) en vez de quedarse encendida, útil si no está siempre enchufada; el desbloqueo sigue siendo manual.
- **Reposo sin dejar que Android se duerma** (marcado por defecto): cuando la pantalla está «apagada» (noche, sin movimiento, orden), queda negra con el brillo mínimo y el salvapantallas de Android no ocupa su lugar.

**Salvapantallas**: un reloj (o fotos, o una página de Gladys, ver más abajo) tras un tiempo sin tocar la pantalla, en segundos.

![Salvapantallas](images/tuto-gladys/es/04-veille.png)

**Pantalla apagada cada noche**: toca una hora para ajustarla con las ruedas de horas / minutos.

![Pantalla apagada cada noche](images/tuto-gladys/es/05-nuit.png)

**Detección de movimiento**: la cámara frontal enciende la pantalla cuando alguien pasa y puede apagarla tras un tiempo sin nadie (en segundos, 0 = nunca). Las imágenes se quedan en la tableta y nunca se graban.

![Detección de movimiento](images/tuto-gladys/es/06-mouvement.png)

**Permisos**: para un verdadero modo quiosco, toca **Definir DomoWallDock como pantalla de inicio** y **Permitir mostrar sobre otras apps**.

![Permisos](images/tuto-gladys/es/07-autorisations.png)

Si Android no permite mostrar sobre otras apps, consulta la [solución de problemas](#superposición-mostrar-sobre-otras-apps-denegada).

En la misma pestaña: **copia de seguridad / restauración** de los ajustes en un archivo. Las apps que quieras tener a mano se marcan en la pestaña **Apps del dock**.

Desactiva también la **optimización de batería** de Android para DomoWallDock; si no, el sistema puede cerrar la app ([dontkillmyapp.com](https://dontkillmyapp.com) detalla cada marca).

---

## 4. El calendario de Gladys (pestaña «Servicios»)

![Calendario](images/tuto-gladys/es/08-calendrier.png)

Marca **Botón «Calendario» en el dock**: cuando se muestra Gladys, enseña los calendarios de Gladys (los tuyos y los compartidos), en vista día, semana, mes o agenda.

---

## 5. La tableta en Gladys (MQTT)

La tableta se anuncia sola a Gladys por MQTT y aparece allí como un dispositivo.

**Requisito**: la integración **MQTT** de Gladys configurada (Integraciones → MQTT), con su broker (el que instala Gladys o uno existente) y un usuario / contraseña.

![Ajustes MQTT](images/tuto-gladys/es/10-mqtt.png)

1. En la pestaña **Servicios → MQTT**, marca **Conectar la tableta a un broker MQTT**.
2. Rellena la **dirección del broker**, el **puerto** (1883), el **usuario** y la **contraseña**.
3. Toca **Probar la conexión MQTT**: se espera ✅.
4. **Guardar**.
5. En Gladys: **Integraciones → MQTT → dispositivos descubiertos**, añade **«DomoWallDock …»**.

Obtienes en Gladys:

| Función | Tipo |
|---|---|
| Batería (%), temperatura de la batería | sensores |
| Cargando, Carga solicitada, Movimiento | sensores sí / no |
| Pantalla | interruptor (encender / apagar) |
| Recargar el panel, Volver al panel | botones |

![La tableta en Gladys, con sus 8 funciones (Gladys en francés)](images/tuto-gladys/gladys-mqtt.png)

Por ejemplo, puedes encender la pantalla de la tableta cuando alguien llama al timbre, o apagarla cuando la casa pasa a modo ausente.

---

## 6. Cuidar la batería de una tableta siempre enchufada

Una batería mantenida al 100 % todo el tiempo se desgasta y puede hincharse. Android prohíbe a una app cortar la carga: por eso DomoWallDock publica un sensor **«Carga solicitada»** y Gladys controla un **enchufe inteligente** en el cargador.

![Gestión de la carga](images/tuto-gladys/es/09-batterie.png)

1. Enchufa el cargador de la tableta en un enchufe inteligente ya gestionado por Gladys.
2. En la pestaña **Servicios → Batería**, marca **Gestionar la carga** (MQTT debe estar activo). Ajusta los umbrales: carga por debajo del 30 %, parada al 80 % por defecto.
3. En Gladys, crea dos escenas que se activen con el cambio de estado de **«Carga solicitada»**:
   - pasa a **1** → **encender** el enchufe del cargador;
   - pasa a **0** → **apagar** el enchufe.

Si la tableta desaparece de la red (cuelgue, Wi-Fi caído), el broker vuelve a poner sola «Carga solicitada» a 1: el enchufe se enciende de nuevo y la batería no se agota.

---

## 7. Salvapantallas: fotos o una página de Gladys

![Salvapantallas de fotos o página](images/tuto-gladys/es/11-photos.png)

En lugar del reloj, el salvapantallas puede mostrar:

- un **álbum de [Immich](https://immich.app/)**: dirección de Immich, clave de API y enlace del álbum, luego **Probar Immich**. La casilla **«Usar Immich…»** permite desactivarlo sin borrar la dirección, la clave ni el álbum.
- una **carpeta de fotos** de la tableta;
- una **página de Gladys**, por ejemplo un panel sencillo `/dashboard/salvapantallas` (tiene prioridad sobre las fotos).

**Clave de API de Immich (permisos mínimos)**:

1. En Immich, abra el menú de su perfil (arriba a la derecha) → **Configuración de la cuenta** → **Claves de API** → **Nueva clave de API**.
2. Póngale un nombre (por ejemplo `DomoWallDock`) y marque solo estos tres permisos:
   - `album.read`: leer el álbum;
   - `asset.read`: listar las fotos del álbum;
   - `asset.view`: mostrar las miniaturas.
3. Confirme y **copie la clave enseguida**: Immich la muestra una sola vez.

Con `album.read` solo el álbum se puede leer pero no se muestra ninguna foto: **Probar Immich** comprueba los tres permisos e indica el que falta. **Enlace del álbum**: abra el álbum en Immich y copie la dirección de la página (`…/albums/` seguido de un identificador); el identificador solo también funciona.

Las fotos pueden limitarse a ciertos **días** y **horas** (casilla «Limitar el salvapantallas de fotos…»): fuera de ellos el salvapantallas muestra el reloj sobre negro y la pantalla queda oscura. Una franja puede cruzar la medianoche (p. ej. 20:00 a 07:00). Puede añadir **varias franjas**, cada una con sus días y horas (por ejemplo 7–9 y 18–22 h entre semana, 10–23 h el fin de semana). Con la opción **«Pantalla apagada fuera de las franjas, encendida durante ellas»**, la pantalla se apaga al terminar una franja, se enciende al empezar la siguiente y no se apaga por falta de movimiento durante una franja (fuera de ellas la enciende un toque o un movimiento).

---

## 8. Los demás servicios

Cuando eliges Gladys, la app desmarca sola el **proxy Bluetooth** y el asistente de voz **Jarvis** (pasan por Home Assistant), así como el reproductor de **Music Assistant** (pestaña **Servicios HA**). Puedes volver a marcarlos: por ejemplo si también usas Home Assistant, o un servidor Music Assistant (funciona con o sin Home Assistant).

---

## 9. En el día a día

- El asa **▲** abre el dock: tus apps, el calendario, **Recargar** la página, **Ajustes**.
- Si Gladys deja de responder, una pantalla de emergencia muestra la hora; el panel vuelve solo.
- **Actualización**: Ajustes → Generales → Actualizaciones. La app consulta las releases de GitHub; marca **Instalar automáticamente las nuevas versiones** o pulsa **Comprobar e instalar ahora** (Android pide una confirmación en pantalla). Marca **Recibir también las versiones beta** para las betas. Instalar el APK a mano encima del anterior sigue funcionando, se conservan los ajustes. Los mismos botones **Buscar actualizaciones** e **Instalar ahora** existen en la página web de ajustes; Android sigue pidiendo confirmar la instalación en la pantalla de la tableta.
- Antes de un cambio importante: **Guardar los ajustes…** en la pestaña Generales.

---

## 10. Solución de problemas

### Aparece el salvapantallas de Android en lugar del reposo

Desde la versión 0.29.1, deje marcadas «Mantener la pantalla encendida» y «Reposo sin dejar que Android se duerma» (pestaña «Generales»): no hace falta ningún ajuste de Android ni ADB. En reposo la pantalla queda negra con el brillo mínimo, lo que deja una leve retroiluminación en un LCD. Si pulsa el botón de encendido, Android se duerme igualmente. Para un negro más completo, marque también **«Reposo en negro total: brillo 0»**: en muchas tabletas se corta la retroiluminación, sin perder el despertar por toque, movimiento u orden.

### Superposición («Mostrar sobre otras apps») denegada

Sin este permiso, la vuelta automática al panel no funciona. Prueba primero el método 1; si la opción sigue sin estar disponible en los menús, usa el método 2.

#### Método 1: desde los menús de Android

Probado y confirmado en **LineageOS 24**. Causa probable: los «ajustes restringidos» de Android 13 y posteriores para las apps instaladas fuera de Play Store.

1. Abre **Ajustes → Aplicaciones → DomoWallDock**.
2. Toca el menú **⋮** (arriba a la derecha) → **Permitir ajustes restringidos** y confirma con el código o la huella.
3. Abre **Ajustes → Aplicaciones → Acceso especial de aplicaciones → Mostrar sobre otras aplicaciones → DomoWallDock** y activa la opción.

Si el menú **⋮** no aparece: abre DomoWallDock, intenta activar la opción para provocar el bloqueo y vuelve a **Información de la aplicación**.

#### Método 2: con ADB, sin root

Método aportado por **Spenceur** (foro de Gladys) en una tableta Android 11 que mostraba «Función no disponible». ¡Gracias, Spenceur!

**1. Instalar ADB en el ordenador** (también hace falta un cable USB que transfiera datos):

- **Mac con Homebrew**: `brew install android-platform-tools`.
- **Windows**: descarga las [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), descomprime el ZIP, abre la carpeta `platform-tools`, escribe `powershell` en la barra de direcciones del Explorador y pulsa **Intro**. En los comandos siguientes, sustituye `adb` por `.\adb.exe`.
- **Mac sin Homebrew o Linux**: descarga las mismas Platform-Tools, descomprímelas y abre un terminal en la carpeta. Sustituye `adb` por `./adb`.

**2. Activar la depuración USB en la tableta**:

1. **Ajustes → Información de la tableta**: toca 7 veces **Número de compilación** (introduce el código si lo pide).
2. **Ajustes → Opciones para desarrolladores** (a veces dentro de **Sistema**): activa **Depuración USB**.
3. Conecta la tableta desbloqueada y toca **Permitir** en la pregunta «¿Permitir depuración USB?».

**3. Comprobar que se detecta la tableta**:

```bash
adb devices
```

Debe aparecer un identificador seguido de `device`. Si va seguido de `unauthorized`, acepta la petición en la tableta y repite el comando. Si la lista está vacía, cambia de cable o de puerto USB.

**4. Permitir la superposición** (DomoWallDock ya debe estar instalada):

```bash
adb shell appops set fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW allow
adb shell appops get fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW
```

El primer comando puede no mostrar nada. El segundo debe mostrar `SYSTEM_ALERT_WINDOW: allow`. Puede aparecer un `rejectTime=...` de un rechazo anterior: no molesta.

**5. Cerrar la app por completo**:

```bash
adb shell am force-stop fr.mcflypartages.domowalldock
```

Vuelve a abrir DomoWallDock y prueba directamente la función que pedía la superposición. El menú de Android puede seguir mostrando «Función no disponible» aunque la función vaya bien en la app.

**6. Cuando la prueba salga bien**, desconecta la tableta y **desactiva la depuración USB**.
