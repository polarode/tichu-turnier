import { createFileRoute } from '@tanstack/react-router';

import { NewGame } from '@/features/games/tichu/components/new-game.component.tsx';

/** Step 1 of a Tichu Game in a Circle: the line-up, by the Circle's address. */
function NewTichuGameRoute() {
    const { slug } = Route.useParams();
    return <NewGame slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/tichu/new')({
    component: NewTichuGameRoute,
});
