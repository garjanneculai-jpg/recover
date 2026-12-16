# Política de privacidad — Gnitia Recover

*Última actualización: 16 de diciembre de 2026 · Versión 4*

> Esto es una traducción. La política original está redactada en rumano (`PRIVACY.md`); en caso de diferencias entre ambas versiones, prevalece la versión rumana.

## En resumen
- **Gnitia no recibe, no ve ni guarda ningún dato.** Todo se queda en tu teléfono.
- La app **no tiene permiso de acceso a Internet**: técnicamente, no puede enviar nada a ninguna parte.
- Sin publicidad, sin estadísticas, sin cuentas, sin servicios de terceros.

## 1. Responsable de los datos
Gnitia Recover es una app gratuita y de código abierto que funciona **totalmente en local**.
El desarrollador (Gnitia, www.gnitia.com) no recoge ni trata datos personales a través de la app.
Los datos guardados están solo en tu dispositivo y bajo tu control exclusivo.

## 2. Qué se guarda en tu teléfono
Solo si activas las funciones correspondientes, y solo para las apps que marques:

| Datos | Origen | Finalidad |
|---|---|---|
| Nombre del remitente, nombre del chat, texto y hora del mensaje | las notificaciones recibidas en tu teléfono | para ver los mensajes aunque el remitente los elimine o los modifique |
| Imágenes adjuntas a las notificaciones | las notificaciones recibidas | ídem |
| Copias de fotos, vídeos, mensajes de voz, documentos y estados | las carpetas multimedia de WhatsApp, WhatsApp Business, Telegram, Viber en tu teléfono | para conservarlos aunque se elimine el original |
| Copias de archivos de las **carpetas adicionales** que elijas | esas carpetas del teléfono | para conservarlos aunque se elimine el original |
| **Historial de todas las notificaciones** (título, texto, hora, app) — *desactivado por defecto* | todas las notificaciones recibidas en el teléfono, de cualquier app | para leer una notificación cerrada por error |
| **SMS y MMS** (número, texto, fecha, recibido/enviado; en los MMS también fotos / vídeo / audio adjuntos) — *desactivado por defecto* | el almacén de mensajes de tu teléfono | para tener una copia y poder devolverlos al teléfono |
| SMS recibidos **solo mientras** Gnitia Recover es la app de mensajes predeterminada (durante una restauración) | la red móvil, a través de Android | para que no se pierdan: se escriben en el almacén de mensajes del teléfono y en la copia |
| **Historial de llamadas** (número, nombre guardado por el teléfono, fecha, duración, tipo) — *desactivado por defecto* | el registro de llamadas del teléfono | ídem; los nombres también aparecen junto a los SMS, sin acceso a los contactos |
| Mensajes que envías con **Responder** en la app | tú | para que aparezcan en el chat |
| Palabras clave, chats fijados / bloqueados / excluidos, apps con notificaciones ocultas | tú | funcionamiento de estas opciones |
| Tus ajustes (apps marcadas, PIN, idioma, tema, etc.) | tú | funcionamiento de la app |
| Una clave derivada de la contraseña de las copias (PBKDF2), **no la contraseña en sí** | tú | para poder cifrar las copias automáticas |

La app **no lee** los chats dentro de otras apps, no accede a tus cuentas ni se conecta a los servidores de WhatsApp, Meta, Telegram, etc.

## 3. Permisos utilizados
- **Acceso a las notificaciones** — para guardar los mensajes de las notificaciones de las apps marcadas.
- **Acceso a todos los archivos** (opcional) — para copiar los archivos multimedia recibidos.
- **Notificaciones** — para avisarte cuando se elimina o modifica un mensaje, y para las alertas por palabra clave y el estado del servicio.
- **Huella / rostro** (opcional) — para bloquear la app. Los datos biométricos permanecen en el sistema Android; la app nunca los ve.
- **Ignorar la optimización de batería** (opcional) — para que Android no detenga la app.
- **Servicio en primer plano** (opcional, desactivado por defecto) — una notificación permanente que mantiene la app activa.
- **Lectura de los SMS y del registro de llamadas** (opcional, solicitada solo cuando activas su copia) y **escritura del registro
  de llamadas** (solo cuando eliges restaurar las llamadas).
- **Función de app de mensajes predeterminada** y **recepción de SMS / MMS** (solo si inicias una restauración de SMS y aceptas) —
  la única forma en que Android permite volver a escribir mensajes en el teléfono. La app **no tiene permiso para enviar SMS**.
  Puedes retirarle esa función en cualquier momento eligiendo otra app de mensajes en los Ajustes del teléfono.
- **Inicio tras reiniciar** — solo para reprogramar las comprobaciones locales y el widget.
- **Respuesta a notificaciones** — usa el botón «Responder» que la app de mensajería pone en su propia notificación; sin acceso a tu cuenta.

La app no pide acceso a Internet, a los contactos, a la ubicación, al micrófono ni a la cámara.

## 4. Dónde y durante cuánto tiempo se guardan
- En el almacenamiento privado de la app, en el teléfono. No se incluyen en las copias de seguridad automáticas de Google.
- Durante el tiempo que elijas: «Siempre», 30 días, 90 días o 1 año (Ajustes → Conservar historial).
- Una **copia de seguridad** solo se crea cuando la pides o, si activas la copia automática, periódicamente en la carpeta que elijas
  (por ejemplo una carpeta sincronizada con Google Drive). Se conservan las 3 últimas copias automáticas. A partir de ahí, su
  custodia es responsabilidad tuya.
- Puedes proteger las copias con una **contraseña** (cifrado AES-256 con comprobación de integridad). Sin contraseña, el archivo no
  está cifrado — guárdalo en un lugar seguro.
- **La exportación de SMS y llamadas** a una página web solo se hace cuando la pides, en el lugar que elijas; ese archivo no está cifrado.
- El widget de la pantalla de inicio muestra los últimos mensajes eliminados (nunca el texto de los chats bloqueados; ningún texto
  si hay un PIN o huella configurados, o si así lo eliges).

## 5. Eliminación de los datos
- Ajustes → «Eliminar todo el historial», o eliminar un chat / un mensaje / un archivo / el historial de notificaciones.
- Desinstalar la app borra definitivamente todo lo que ha guardado (las copias exportadas a otro lugar no se ven afectadas).

## 6. Datos de otras personas
Los mensajes guardados proceden de otras personas. La app está destinada **exclusivamente al uso personal**, en tu propio teléfono,
para mensajes que ya has recibido. Ese uso puramente personal queda fuera del ámbito del RGPD (art. 2, apartado 2, letra c), del
Reglamento (UE) 2016/679). Si usas los mensajes de otras personas con otro fin (los publicas, los compartes, los usas contra
alguien), pasas a ser tú el responsable de cumplir la ley.

## 7. Edad mínima
La app está destinada a personas de al menos 16 años.

## 8. Tus derechos
Gnitia no tiene datos sobre ti, así que no hay nada que facilitarte, corregir o eliminar: tú lo controlas todo directamente desde
la app. Tienes derecho a presentar una reclamación ante una autoridad de protección de datos — en Rumanía la ANSPDCP
(www.dataprotection.ro), en España la AEPD, o la autoridad de tu país de residencia.

## 9. Cambios
Si esta política cambia, la nueva versión se publicará aquí y la app te pedirá que la aceptes de nuevo.

## 10. Contacto
www.gnitia.com
