import { createFileRoute } from '@tanstack/react-router';

import { NewGameScore } from '@/features/games/tichu/components/new-game-score.component.tsx';

/** Step 2 of a Tichu Game in a Circle: the grid for the line-up picked in step 1, by the Circle's address. */
function NewTichuGameScoreRoute() {
    const { slug } = Route.useParams();
    return <NewGameScore slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/tichu_/new/score')({
    component: NewTichuGameScoreRoute,
});
