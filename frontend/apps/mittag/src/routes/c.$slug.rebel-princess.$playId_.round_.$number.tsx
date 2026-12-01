import { createFileRoute } from '@tanstack/react-router';

import { RoundEntry } from '@/features/games/rebel-princess/components/round-entry.component.tsx';

/** The correction of one stored Round of a Rebel Princess Play, by the Circle's address, the Play's id and the Round's number. */
function RebelPrincessRoundCorrectionRoute() {
    const { slug, playId, number } = Route.useParams();
    return <RoundEntry slug={slug} playId={playId} number={Number(number)} />;
}

export const Route = createFileRoute('/c/$slug/rebel-princess/$playId_/round_/$number')({
    component: RebelPrincessRoundCorrectionRoute,
});
