import type { RecentPlay } from '@/domain/play.domain.ts';
import { ParticipantNames } from '@/features/plays/components/participant-names.component.tsx';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';

/**
 * The card of a Play without its own card: the Game Type's name as a chip, then the participants in
 * seat order, Guests in italics. Used for a Game Type with no card, and for a Play whose details
 * cannot be read.
 */
export function GenericPlayCard({ play, gameName }: { play: RecentPlay; gameName: string }) {
    const seated = [...play.participants].sort((a, b) => a.seat - b.seat);
    return (
        <PlayCardFrame startedAt={play.startedAt} gameName={gameName}>
            <p className="mt-1 leading-snug">
                <ParticipantNames seats={seated} />
            </p>
        </PlayCardFrame>
    );
}
