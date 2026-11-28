import type { RulesKey } from './en.ts';

/** German catalog of the shared Tichu rules package. Typed as `Record<RulesKey, string>`, so a missing or unknown key is a compile error. */
export const rulesDe: Record<RulesKey, string> = {
    'tichu.validation.positions':
        'Setze die Platzierung jedes Spielers (1–4, oder 1 und 2 bei einem Doppelsieg).',
    'tichu.finish.label': 'Fertig',
    'tichu.finish.assign': 'Nächste Platzierung setzen',
    'tichu.finish.reset': 'Platzierung zurücksetzen',
    'tichu.call.label': 'Tichu-Ansage',
    'tichu.call.none': 'keine',
    'tichu.call.prompt': 'Ansage',
    'tichu.call.small': 'Tichu',
    'tichu.call.grand': 'Großes',
    'tichu.bombs.label': 'Bomben',
    'tichu.bonus.explain': 'Bonuspunkte – {team}',
    'tichu.bonus.smallTichu': 'Tichu {name}',
    'tichu.bonus.grandTichu': 'Großes Tichu {name}',
    'tichu.bonus.succeeded': 'geschafft',
    'tichu.bonus.failed': 'gescheitert',
    'tichu.bonus.doubleWin': 'Doppelsieg',
    'tichu.baseScore.label': 'Punkte',
    'tichu.baseScore.decrease': '5 Punkte weniger',
    'tichu.baseScore.increase': '5 Punkte mehr',
    'tichu.baseScore.valueText': '{team0} {points0}, {team1} {points1}',
    'tichu.winner': 'Gewinner',
    'tichu.beschiss.label': 'Beschiss',
};
