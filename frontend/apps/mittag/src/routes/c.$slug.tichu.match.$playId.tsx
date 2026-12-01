import { createFileRoute } from '@tanstack/react-router';

import { MatchProgressScreen } from '@/features/games/tichu/components/match-progress-screen.component.tsx';

/** The progress screen of a Tichu Match, by the Circle's address and the Match's Play id. */
function TichuMatchRoute() {
    const { slug, playId } = Route.useParams();
    return <MatchProgressScreen slug={slug} playId={playId} />;
}

export const Route = createFileRoute('/c/$slug/tichu/match/$playId')({
    // A tie at or past the Target arrives as `?tie=true` after a Game is saved.
    validateSearch: (search: Record<string, unknown>): { tie?: true } =>
        search.tie === true ? { tie: true } : {},
    component: TichuMatchRoute,
});
