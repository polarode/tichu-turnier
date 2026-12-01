import type { ListedPlay } from '@/domain/play.domain.ts';
import type { TichuPlaySeatDetails } from '@/domain/tichu-game.domain.ts';
import {
    callLineOf,
    type TichuCardSeat,
    TichuGameCard,
} from '@/features/games/tichu/components/tichu-game-card.component.tsx';
import { TichuMatchCard } from '@/features/games/tichu/components/tichu-match-card.component.tsx';
import { GenericPlayCard } from '@/features/plays/components/generic-play-card.component.tsx';
import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The compact card of a Tichu Play: a Standalone Game as the Tichu Game card with the Game Type's
 * chip, a Match as its Match card linking to its progress. A Play whose details cannot be read shows
 * the generic card.
 */
export function TichuPlayCard({ play, slug }: { play: ListedPlay; slug: string }) {
    const { t } = useI18n();
    const details = tichuPlayDetailsFrom(play.details);
    if (details === null) return <GenericPlayCard play={play} gameName={t('games.tichu.name')} />;
    if (details.kind === 'match') {
        return <TichuMatchCard play={play} slug={slug} details={details} />;
    }
    const seats = seatsOf(play, details.seats);
    if (seats === null) return <GenericPlayCard play={play} gameName={t('games.tichu.name')} />;

    return (
        <TichuGameCard
            at={play.lastActivityAt}
            gameName={t('games.tichu.name')}
            teamScores={details.teamScores}
            doubleWin={details.doubleWin}
            beschiss={details.beschiss}
            seats={seats}
        />
    );
}

/** Each seat's line in seat order, or null while a seat has no Participant. */
function seatsOf(play: ListedPlay, details: TichuPlaySeatDetails[] | null): TichuCardSeat[] | null {
    const lines: TichuCardSeat[] = [];
    for (const seat of [0, 1, 2, 3]) {
        const participant = play.participants.find((item) => item.seat === seat);
        if (participant === undefined) return null;
        const detail = details?.find((item) => item.seat === seat);
        lines.push({
            seat,
            participant: participant.participant,
            call: detail === undefined ? null : callLineOf(detail.call, detail.position),
            bombs: detail?.bombs ?? 0,
        });
    }
    return lines;
}
