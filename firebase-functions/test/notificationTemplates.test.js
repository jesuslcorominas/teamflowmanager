const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const { resolveNotificationText } = require('../notificationTemplates');

describe('notification templates', () => {
  it('assigned as coach names the team', () => {
    assert.deepEqual(resolveNotificationText('ASSIGNED_AS_COACH', { teamName: 'Alevín A' }), {
      title: 'Has sido asignado como entrenador',
      body: 'Has sido asignado como entrenador del equipo Alevín A',
    });
  });

  it('member waiting carries no personal data', () => {
    assert.deepEqual(resolveNotificationText('USER_WAITING_FOR_ASSIGNMENT', {}), {
      title: 'Nuevo miembro esperando asignación',
      body: 'Un miembro de tu club está esperando que le asignes un equipo',
    });
  });

  it('match start puts the home team first', () => {
    const home = resolveNotificationText('MATCH_START', { teamName: 'Alevín A', opponent: 'Rival', isHome: 'true' });
    const away = resolveNotificationText('MATCH_START', { teamName: 'Alevín A', opponent: 'Rival', isHome: 'false' });
    assert.deepEqual(home, { title: 'Comienza el partido de Alevín A', body: 'Alevín A vs Rival' });
    assert.deepEqual(away, { title: 'Comienza el partido de Alevín A', body: 'Rival vs Alevín A' });
  });

  it('match end shows the final score and the winner', () => {
    assert.deepEqual(
      resolveNotificationText('MATCH_END', {
        teamName: 'Alevín A', opponent: 'Rival', teamGoals: '3', opponentGoals: '1', isHome: 'true',
      }),
      { title: 'Fin del partido — Alevín A 3-1 Rival', body: 'Resultado final: 3-1 a favor de Alevín A' },
    );
    assert.deepEqual(
      resolveNotificationText('MATCH_END', {
        teamName: 'Alevín A', opponent: 'Rival', teamGoals: '2', opponentGoals: '2', isHome: 'false',
      }),
      { title: 'Fin del partido — Rival 2-2 Alevín A', body: 'Resultado final: 2-2 empate' },
    );
  });

  it('goal names the scoring team and the minute', () => {
    assert.deepEqual(
      resolveNotificationText('GOAL', {
        teamName: 'Alevín A', opponentName: 'Rival', teamGoals: '1', opponentGoals: '0',
        isOpponentGoal: 'false', isHome: 'true', minuteOfPlay: '12',
      }),
      { title: "Gol de Alevín A (min. 12')", body: 'Alevín A 1-0 Rival' },
    );
    assert.deepEqual(
      resolveNotificationText('GOAL', {
        teamName: 'Alevín A', opponentName: 'Rival', teamGoals: '1', opponentGoals: '1',
        isOpponentGoal: 'true', isHome: 'false',
      }),
      { title: 'Gol de Rival', body: 'Rival 1-1 Alevín A' },
    );
  });
});
