import { Layers } from 'lucide-react';

import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { TichuPlayCard } from '@/features/games/tichu/components/tichu-play-card.component.tsx';

/** Tichu as a Game Type: its name, its icon, the New Game screen and its card in the recent list. */
export const TICHU_GAME: GameDescriptor = {
    type: 'TICHU',
    nameKey: 'games.tichu.name',
    icon: Layers,
    newPlayRoute: '/c/$slug/tichu/new',
    PlayCard: TichuPlayCard,
};
