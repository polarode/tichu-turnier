import { Crown } from 'lucide-react';

import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { RebelPrincessPlayCard } from '@/features/games/rebel-princess/components/rebel-princess-play-card.component.tsx';

/** Rebel Princess as a Game Type: its name, its icon, the New Play screen and its card in the Play lists. */
export const REBEL_PRINCESS_GAME: GameDescriptor = {
    type: 'REBEL_PRINCESS',
    nameKey: 'games.rebelPrincess.name',
    icon: Crown,
    newPlayRoute: '/c/$slug/rebel-princess/new',
    PlayCard: RebelPrincessPlayCard,
};
