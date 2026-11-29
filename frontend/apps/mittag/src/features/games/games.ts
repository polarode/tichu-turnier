import type { GameDescriptor } from '@/features/games/game-descriptor.ts';
import { TICHU_GAME } from '@/features/games/tichu/tichu.descriptor.tsx';

/** Every Game Type the app can record. Each Game Type adds its descriptor here. */
export const GAMES: GameDescriptor[] = [TICHU_GAME];
