/**
 * Notification templates shared by the notification functions.
 *
 * The server owns every visible text of a push notification: callers only pick
 * the template and supply its bounded parameters.
 */

/**
 * Resolve default (Spanish) title and body for a typed notification.
 * The client app should override this text using its own localized string resources.
 */
function resolveNotificationText(type, params) {
  switch (type) {
    case 'ASSIGNED_AS_COACH':
      return {
        title: 'Has sido asignado como entrenador',
        body: `Has sido asignado como entrenador del equipo ${params.teamName || ''}`,
      };
    case 'USER_WAITING_FOR_ASSIGNMENT':
      return {
        title: 'Nuevo miembro esperando asignación',
        body: 'Un miembro de tu club está esperando que le asignes un equipo',
      };
    case 'MATCH_START': {
      const order = homeAwayOrder(params, params.teamName || '', params.opponent || '', 0, 0);
      return {
        title: `Comienza el partido de ${params.teamName || ''}`,
        body: `${order.leftName} vs ${order.rightName}`,
      };
    }
    case 'MATCH_END': {
      const tg = parseInt(params.teamGoals || '0', 10);
      const og = parseInt(params.opponentGoals || '0', 10);
      const result = tg > og ? `a favor de ${params.teamName}` : tg < og ? `a favor de ${params.opponent}` : 'empate';
      const order = homeAwayOrder(params, params.teamName || '', params.opponent || '', tg, og);
      const score = `${order.leftGoals}-${order.rightGoals}`;
      return {
        title: `Fin del partido — ${order.leftName} ${score} ${order.rightName}`,
        body: `Resultado final: ${score} ${result}`,
      };
    }
    case 'GOAL': {
      const tg = parseInt(params.teamGoals || '0', 10);
      const og = parseInt(params.opponentGoals || '0', 10);
      const minute = params.minuteOfPlay ? ` (min. ${params.minuteOfPlay}')` : '';
      const isOpponentGoal = params.isOpponentGoal === 'true';
      const scoringTeam = isOpponentGoal ? (params.opponentName || 'Rival') : (params.teamName || '');
      const order = homeAwayOrder(params, params.teamName || '', params.opponentName || '', tg, og);
      return {
        title: `Gol de ${scoringTeam}${minute}`,
        body: `${order.leftName} ${order.leftGoals}-${order.rightGoals} ${order.rightName}`,
      };
    }
    default:
      console.warn('[sendNotification] Unknown notification type:', type);
      return { title: type, body: JSON.stringify(params) };
  }
}

/**
 * Order both teams as a scoreboard does: home team on the left, away team on the right.
 * Goals keep their meaning (teamGoals are always ours); only the display order changes.
 * A payload without isHome (older app versions) is treated as a home match.
 */
function homeAwayOrder(params, teamName, opponentName, teamGoals, opponentGoals) {
  if (params.isHome === 'false') {
    return { leftName: opponentName, rightName: teamName, leftGoals: opponentGoals, rightGoals: teamGoals };
  }
  return { leftName: teamName, rightName: opponentName, leftGoals: teamGoals, rightGoals: opponentGoals };
}

module.exports = { resolveNotificationText, homeAwayOrder };
