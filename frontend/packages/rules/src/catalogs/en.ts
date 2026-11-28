/**
 * English catalog of the shared Tichu rules package. `RulesKey` is derived from
 * it, and `de.ts` must cover the exact same keys. Turnier spreads these keys
 * into its own catalogs, so every key lives under the `tichu.` prefix.
 */
export const rulesEn = {
    'tichu.validation.positions':
        'Set each player\u2019s finishing position (1\u20134, or 1 and 2 for a double win).',
    'tichu.finish.label': 'Finish',
    'tichu.finish.assign': 'Set the next finishing position',
    'tichu.finish.reset': 'Reset the finishing position',
    'tichu.call.label': 'Tichu call',
    'tichu.call.none': 'none',
    'tichu.call.prompt': 'Call',
    'tichu.call.small': 'Tichu',
    'tichu.call.grand': 'Grand',
    'tichu.bombs.label': 'Bombs',
    'tichu.bonus.explain': 'Bonus points – {team}',
    'tichu.bonus.smallTichu': 'Tichu {name}',
    'tichu.bonus.grandTichu': 'Grand Tichu {name}',
    'tichu.bonus.succeeded': 'succeeded',
    'tichu.bonus.failed': 'failed',
    'tichu.bonus.doubleWin': 'Double win',
    'tichu.baseScore.label': 'Base score',
    'tichu.baseScore.decrease': '5 points less',
    'tichu.baseScore.increase': '5 points more',
    'tichu.baseScore.valueText': '{team0} {points0}, {team1} {points1}',
    'tichu.winner': 'Winner',
    'tichu.beschiss.label': 'Beschiss',
} as const satisfies Record<string, string>;

/** Union of every translation key the rules package renders. */
export type RulesKey = keyof typeof rulesEn;
