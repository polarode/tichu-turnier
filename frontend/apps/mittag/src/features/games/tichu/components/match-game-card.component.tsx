import type { TichuGameSeat } from '@/domain/tichu-game.domain.ts';
import type { TichuMatchGame } from '@/domain/tichu-match.domain.ts';
import {
    callLineOf,
    TichuGameCard,
    type TichuCardSeat,
} from '@/features/games/tichu/components/tichu-game-card.component.tsx';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * One Game of a Match as a compact card: "Game n" and the Game's recording time in the header, no
 * Game Type chip. Seats are read in seat order, so a substitute shows under the seat it took.
 */
export function MatchGameCard({ game }: { game: TichuMatchGame }) {
    const { t } = useI18n();
    const [first, second] = game.teams;
    const seats: TichuCardSeat[] = [
        ...seatsOfTeam(first.seats, 0),
        ...seatsOfTeam(second.seats, 2),
    ];
    return (
        <TichuGameCard
            startedAt={game.recordedAt}
            title={fillPlaceholders(t('tichu.match.gameTitle'), { n: String(game.number) })}
            teamScores={[first.score, second.score]}
            doubleWin={game.doubleWin}
            beschiss={game.beschiss}
            seats={seats}
        />
    );
}

function seatsOfTeam(
    teamSeats: readonly [TichuGameSeat, TichuGameSeat],
    firstSeat: number,
): TichuCardSeat[] {
    return teamSeats.map((seat, index) => ({
        seat: firstSeat + index,
        participant: seat.participant,
        call: callLineOf(seat.call, seat.position),
        bombs: seat.bombs,
    }));
}
