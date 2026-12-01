import { createFileRoute } from '@tanstack/react-router';

import { NewMatch } from '@/features/games/tichu/components/new-match.component.tsx';

/** The New Match screen of a Circle: the Target and the line-up of Game 1, by the Circle's address. */
function NewTichuMatchRoute() {
    const { slug } = Route.useParams();
    return <NewMatch slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/tichu/match/new')({
    component: NewTichuMatchRoute,
});
