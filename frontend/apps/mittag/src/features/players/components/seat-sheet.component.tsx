import { Button } from '@tichu/ui/button.tsx';
import {
    Dialog,
    DialogContent,
    DialogFooter,
    DialogHeader,
    DialogTitle,
} from '@tichu/ui/dialog.tsx';
import { Input } from '@tichu/ui/input.tsx';
import { useState } from 'react';

import { isPlayerNameTaken } from '@/shared/api/api-error.ts';
import type { Participant } from '@/domain/play.domain.ts';
import { normalizePlayerName, samePlayerName, type Player } from '@/domain/player.domain.ts';
import { useAddPlayer } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

interface SeatSheetProps {
    open: boolean;
    onOpenChange: (open: boolean) => void;
    /** The Circle whose Players the sheet adds to. */
    slug: string;
    /** Already-localized heading that names the seat. */
    title: string;
    /** The Players offered for this seat, in the order given. */
    players: Player[];
    /** Every Player of the Circle, seated or not: a typed name matching one of them is not new. */
    allPlayers: Player[];
    /** Names of the Guests seated in the other seats. */
    guestNames: string[];
    /** Who sits in the seat now; "Clear seat" is offered only when someone does. */
    current: Participant | null;
    onPick: (participant: Participant) => void;
    onClear: () => void;
}

/**
 * The picker for one seat: a search field over the given Players, one button per match, the
 * typed name as a New Player or a Guest when neither a Player of the Circle nor a seated Guest
 * has it, and a clear action for a filled seat. Anchored near the top on small screens so the
 * on-screen keyboard does not cover the list. Matches are case-insensitive substrings.
 */
export function SeatSheet({
    open,
    onOpenChange,
    slug,
    title,
    players,
    allPlayers,
    guestNames,
    current,
    onPick,
    onClear,
}: SeatSheetProps) {
    const { t } = useI18n();
    const addPlayer = useAddPlayer(slug);
    const [query, setQuery] = useState('');
    const [addError, setAddError] = useState<unknown>(null);

    const typed = normalizePlayerName(query);
    const needle = typed.toLocaleLowerCase();
    const matches =
        needle === ''
            ? players
            : players.filter((player) => player.name.toLocaleLowerCase().includes(needle));
    const isPlayerName = typed !== '' && allPlayers.some((p) => samePlayerName(p.name, typed));
    const isGuestName = typed !== '' && guestNames.some((guest) => samePlayerName(guest, typed));
    const offersNewNames = typed !== '' && !isPlayerName && !isGuestName;

    async function createPlayer() {
        setAddError(null);
        try {
            onPick(asPlayerParticipant(await addPlayer.mutateAsync(typed)));
        } catch (error) {
            setAddError(error);
        }
    }

    return (
        <Dialog open={open} onOpenChange={onOpenChange}>
            <DialogContent
                closeLabel={t('players.sheet.close')}
                className="top-4 translate-y-0 sm:top-1/2 sm:-translate-y-1/2"
            >
                <DialogHeader>
                    <DialogTitle>{title}</DialogTitle>
                </DialogHeader>
                <Input
                    type="search"
                    aria-label={t('players.sheet.search')}
                    placeholder={t('players.sheet.search')}
                    autoComplete="off"
                    value={query}
                    onChange={(event) => {
                        setQuery(event.target.value);
                        setAddError(null);
                    }}
                />
                <div className="max-h-[60vh] overflow-y-auto">
                    <ul className="flex flex-col gap-2">
                        {matches.map((player) => (
                            <li key={player.id}>
                                <Button
                                    type="button"
                                    variant="outline"
                                    size="touch"
                                    className="w-full justify-start"
                                    onClick={() => onPick(asPlayerParticipant(player))}
                                >
                                    {player.name}
                                </Button>
                            </li>
                        ))}
                    </ul>
                    {matches.length === 0 ? (
                        <p className="text-sm text-muted-foreground">{t('players.sheet.empty')}</p>
                    ) : null}
                </div>
                {offersNewNames ? (
                    <div className="flex flex-col gap-2">
                        <Button
                            type="button"
                            variant="outline"
                            size="touch"
                            className="w-full justify-start"
                            disabled={addPlayer.isPending}
                            onClick={createPlayer}
                        >
                            {fillPlaceholders(t('players.sheet.newPlayer'), { name: typed })}
                        </Button>
                        <Button
                            type="button"
                            variant="outline"
                            size="touch"
                            className="w-full justify-start"
                            onClick={() => onPick({ kind: 'guest', name: typed })}
                        >
                            {fillPlaceholders(t('players.sheet.guest'), { name: typed })}
                        </Button>
                    </div>
                ) : null}
                {addError !== null ? (
                    <p role="alert" className="text-sm text-destructive">
                        {isPlayerNameTaken(addError)
                            ? fillPlaceholders(t('players.sheet.nameTaken'), { name: typed })
                            : localizedErrorMessage(addError, t)}
                    </p>
                ) : null}
                {current !== null ? (
                    <DialogFooter>
                        <Button type="button" variant="outline" onClick={onClear}>
                            {t('players.sheet.clear')}
                        </Button>
                    </DialogFooter>
                ) : null}
            </DialogContent>
        </Dialog>
    );
}

function asPlayerParticipant(player: Player): Participant {
    return { kind: 'player', playerId: player.id, name: player.name };
}
