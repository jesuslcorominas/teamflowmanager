# Invitación de entrenador a un equipo

Un Presidente invita a un entrenador por correo desde la lista de equipos. La app guarda la
invitación en `pendingCoachAssignments/{teamId}` (`teamId`, `clubId`, `email`) y deja el correo
en `teams/{teamId}.pendingCoachEmail`. La invitación la acepta el servidor, con la función
`acceptCoachInvitation`: el cliente no escribe `teams` ni `clubMembers`.

## Función `acceptCoachInvitation`

Código en `firebase-functions/acceptCoachInvitation.js` (Admin SDK) y
`acceptCoachInvitationCore.js` (lógica, probada contra el emulador en
`firestore-tests/test/accept-coach-invitation-function.test.js`). Es HTTP de 2.ª generación.

```
POST /acceptCoachInvitation
Authorization: Bearer <ID token de Firebase>
Body: { "teamId": "<id>" }    (opcional)
200: { "acceptedTeamIds": [...], "skippedTeamIds": [...] }
```

| Respuesta | Cuándo |
|---|---|
| 400 `invalid-argument` | `teamId` no es un id de documento válido |
| 400 `missing-profile` | ni el token ni la cuenta tienen nombre |
| 401 | sin token, token inválido o revocado (`checkRevoked`) |
| 403 `unverified-email` | el token no trae un correo verificado |
| 404 `no-invitation` | con `teamId`: no hay invitación de ese equipo para ese correo |
| 405 | método distinto de POST |
| 500 `internal` | cualquier otro fallo |

El correo sale del token (`email`, con `email_verified`), y el `uid` también: el cuerpo solo
aporta `teamId`. Con `teamId` se procesa esa invitación; sin él, todas las del correo. Cada
invitación se resuelve en su propia transacción:

- **Se acepta:** el equipo pasa a `assignedCoachId = uid` y `pendingCoachEmail = null`; se crea
  la ficha `clubMembers/{uid}_{clubId}` con rol `Coach` (sin campo `id`), o se añade `Coach` a la
  que ya hubiera, conservando sus roles; y se borra la invitación.
- **Ya era su equipo:** se borran la invitación y `pendingCoachEmail`, y se completa la ficha `Coach` si faltaba. Si la invitación ya se aceptó en otra llamada, la respuesta con `teamId` también es aceptada.
- **Se salta**, sin escribir nada: el equipo no existe, está archivado, es de otro club o ya
  tiene otro entrenador. La invitación queda para que la resuelva el Presidente.
- **Se salta también sin `teamId`** (inicio de sesión, sin acción del usuario) si la invitación es
  de un club donde el usuario no tiene ficha y ya pertenece a otro club: nadie entra en un club
  que no ha elegido. Desde el enlace (con `teamId`) sí se acepta. Si un usuario nuevo tiene invitaciones de dos clubes, al iniciar sesión
  entra en el primero (por id de equipo); la del otro club solo se acepta desde su enlace.

El correo se compara sin mayúsculas ni espacios en los extremos. Sin `teamId`, la búsqueda se
hace por el correo tal como lo trae el token y en minúsculas, así que una invitación guardada
con otras mayúsculas solo se encuentra por su `teamId`.

## En la app

`CoachInvitationDataSourceImpl` (Ktor, código común de Android e iOS) llama a la función.

- Al iniciar sesión, `ResolvePendingCoachAssignmentsForUserUseCaseImpl` la llama sin `teamId`.
  Un fallo no interrumpe el inicio de sesión.
- El enlace `teamflowmanager://team/accept?teamId=…` (`AcceptTeamInvitationUseCaseImpl`) la llama
  con `teamId`. Sin una invitación para el correo de quien abre el enlace, el enlace no vale.

## Limitación conocida

Con «Iniciar sesión con Apple» y el correo oculto, el correo del token es la dirección de
reenvío de Apple. No coincide con la que escribió el Presidente, así que la invitación no se
puede aceptar. Hay que invitar con esa dirección o entrar con otra cuenta.

## Trabajo siguiente

Con la función, ningún invitado necesita leer `pendingCoachAssignments`. La regla de lectura,
hoy abierta a cualquier usuario con sesión, puede quedarse solo para los Presidentes del club.
Es un cambio de `firestore.rules` aparte.

## Despliegue

No es automático. Primero en dev y después en producción, antes de publicar la versión de la app
que la usa:

```bash
firebase deploy --only functions:acceptCoachInvitation --project teamflow-manager-dev
firebase deploy --only functions:acceptCoachInvitation --project teamflow-manager-897a3
```
