import { Layers } from 'lucide-react';

import type { Play } from '@/domain/play.domain.ts';
import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** Tichu as a Game Type: its name, its icon, the New Game screen and a one-line summary of its Plays. */
export const TICHU_GAME: GameDescriptor = {
    type: 'TICHU',
    nameKey: 'games.tichu.name',
    icon: Layers,
    newPlayRoute: '/c/$slug/tichu/new',
    PlaySummary: TichuPlaySummary,
};

/** Seats 0–1 are Team 1 and seats 2–3 are Team 2, so the names read team by team. Scores come later. */
function TichuPlaySummary({ play }: { play: Play }) {
    const { t } = useI18n();
    const teams = [play.participants.slice(0, 2), play.participants.slice(2, 4)]
        .filter((seats) => seats.length > 0)
        .map((seats) => {
            const [first, second] = seats;
            return first && second ? teamNames(t, first.name, second.name) : (first?.name ?? '');
        });
    const [team1, team2] = teams;
    return (
        <span>
            {team1 !== undefined && team2 !== undefined
                ? fillPlaceholders(t('tichu.play.teamsVersus'), { team1, team2 })
                : team1}
        </span>
    );
}
