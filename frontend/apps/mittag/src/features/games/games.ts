import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { REBEL_PRINCESS_GAME } from '@/features/games/rebel-princess/rebel-princess.descriptor.tsx';
import { TICHU_GAME } from '@/features/games/tichu/tichu.descriptor.tsx';

/** Every Game Type the app can record. Each Game Type adds its descriptor here. */
export const GAMES: GameDescriptor[] = [TICHU_GAME, REBEL_PRINCESS_GAME];
