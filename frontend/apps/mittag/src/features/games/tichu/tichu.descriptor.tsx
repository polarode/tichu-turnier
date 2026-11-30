import { Layers } from 'lucide-react';
import { formatPoints } from '@tichu/rules/game-grid.tsx';

import type { PlaySeat, RecentPlay } from '@/domain/play.domain.ts';
import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import { PlayFallbackSummary } from '@/features/plays/components/play-fallback-summary.component.tsx';
import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** Tichu as a Game Type: its name, its icon, the New Game screen and its summary in the recent list. */
export const TICHU_GAME: GameDescriptor = {
    type: 'TICHU',
    nameKey: 'games.tichu.name',
    icon: Layers,
    newPlayRoute: '/c/$slug/tichu/new',
    PlaySummary: TichuPlaySummary,
};

/** One team as the summary shows it: its names ("Anna & Ben") and its final score. */
interface TeamLine {
    names: string;
    score: number;
}

/**
 * "Anna & Ben 150 · Carl & Dora −50", the winning team in bold (neither on a tie). Details that
 * do not carry two scores, or a missing seat, fall back to the names.
 */
function TichuPlaySummary({ play }: { play: RecentPlay }) {
    const { t } = useI18n();
    const details = tichuPlayDetailsFrom(play.details);
    const lines = details === null ? null : teamLines(play.participants, details.teamScores, t);
    if (lines === null) return <PlayFallbackSummary play={play} />;

    const [first, second] = lines;
    const winner =
        first.score === second.score ? null : first.score > second.score ? first : second;
    const lineElement = (line: TeamLine) => {
        const text = fillPlaceholders(t('tichu.play.teamScore'), {
            names: line.names,
            score: formatPoints(line.score),
        });
        return line === winner ? (
            <strong className="font-semibold">{text}</strong>
        ) : (
            <span>{text}</span>
        );
    };

    return (
        <span>
            {lineElement(first)}
            {t('plays.separator')}
            {lineElement(second)}
        </span>
    );
}

/** Seats 0–1 are Team 1, seats 2–3 Team 2. Null while a seat has no Participant. */
function teamLines(
    participants: PlaySeat[],
    scores: [number, number],
    t: I18n['t'],
): [TeamLine, TeamLine] | null {
    const nameAt = (seat: number) =>
        participants.find((item) => item.seat === seat)?.participant.name;
    const [a, b, c, d] = [nameAt(0), nameAt(1), nameAt(2), nameAt(3)];
    if (a === undefined || b === undefined || c === undefined || d === undefined) return null;
    return [
        { names: teamNames(t, a, b), score: scores[0] },
        { names: teamNames(t, c, d), score: scores[1] },
    ];
}
