import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import type { Player } from '@/domain/player.domain.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { playersQueryKey } from '@/shared/constants/query-keys.ts';

/** The Circle's Players, sorted by name. */
export function playersQueryOptions(slug: string) {
    return {
        queryKey: playersQueryKey(slug),
        queryFn: () => PlayersRepository.list(slug),
    };
}

export function usePlayersQuery(slug: string) {
    return useQuery(playersQueryOptions(slug));
}

/**
 * Creates a Player in the Circle. The new Player goes into the cached list at its sorted
 * place, so the seat sheet shows them without a refetch. With no cached list yet, the
 * next read fetches the full list anyway.
 */
export function useAddPlayer(slug: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (name: string) => PlayersRepository.add(slug, name),
        onSuccess: (player) =>
            queryClient.setQueryData<Player[]>(playersQueryKey(slug), (current) =>
                current === undefined ? current : insertByName(current, player),
            ),
    });
}

/** The backend's order (ListPlayersCommand): by the lower-cased name, then by the name, in code units. */
function insertByName(players: Player[], player: Player): Player[] {
    return [...players, player].sort(compareByName);
}

function compareByName(a: Player, b: Player): number {
    const byKey = compareCodeUnits(a.name.toLowerCase(), b.name.toLowerCase());
    return byKey !== 0 ? byKey : compareCodeUnits(a.name, b.name);
}

function compareCodeUnits(a: string, b: string): number {
    return a < b ? -1 : a > b ? 1 : 0;
}
