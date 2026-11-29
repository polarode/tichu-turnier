import { Badge } from '@tichu/ui/badge.tsx';
import { Button } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { teamTone } from '@tichu/ui/team-tone.ts';
import { useState } from 'react';

import type { Participant } from '@/domain/play.domain.ts';
import { SeatSheet } from '@/features/players/components/seat-sheet.component.tsx';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** Four seats: 0–1 are Team 1, 2–3 are Team 2. Held by the screen that shows the line-up. */
export type Seats = [
    Participant | null,
    Participant | null,
    Participant | null,
    Participant | null,
];

/** Seat `index` of the table as its team number and its place in that team, both 1-based. */
function seatLabel(index: number): { team: number; seat: number } {
    return { team: Math.floor(index / 2) + 1, seat: (index % 2) + 1 };
}

function withSeat(seats: Seats, index: number, value: Participant | null): Seats {
    const next = [...seats] as Seats;
    next[index] = value;
    return next;
}

/**
 * The two team boxes with their seat buttons. A seat opens the seat sheet over the Circle's
 * Players. A Player already seated elsewhere is not offered for this seat, and a Guest seat
 * is labelled as one.
 */
export function LineUp({
    slug,
    seats,
    onSeatsChange,
}: {
    slug: string;
    seats: Seats;
    onSeatsChange: (seats: Seats) => void;
}) {
    const { t } = useI18n();
    const players = usePlayersQuery(slug);
    const [openSeat, setOpenSeat] = useState<number | null>(null);

    const allPlayers = players.data ?? [];

    const playersOfSeat = (index: number) =>
        allPlayers.filter(
            (player) =>
                !seats.some(
                    (seated, other) =>
                        other !== index &&
                        seated?.kind === 'player' &&
                        seated.playerId === player.id,
                ),
        );

    const guestNamesOfOtherSeats = (index: number) =>
        seats.flatMap((seated, other) =>
            other !== index && seated?.kind === 'guest' ? [seated.name] : [],
        );

    return (
        <>
            {players.isError ? (
                <p role="alert" className="text-sm text-destructive">
                    {localizedErrorMessage(players.error, t)}
                </p>
            ) : null}
            <div className="grid gap-4 sm:grid-cols-2">
                {[0, 1].map((team) => {
                    const tone = teamTone(team);
                    return (
                        <section
                            key={team}
                            className={cn('flex flex-col gap-3 rounded-md border p-4', tone.tile)}
                        >
                            <h2 className={cn('text-lg font-semibold', tone.text)}>
                                {fillPlaceholders(t('tichu.newGame.team'), {
                                    n: String(team + 1),
                                })}
                            </h2>
                            {[0, 1].map((seatInTeam) => {
                                const index = team * 2 + seatInTeam;
                                const occupant = seats[index];
                                return (
                                    <Button
                                        key={index}
                                        type="button"
                                        variant="outline"
                                        size="touch"
                                        className="w-full justify-between"
                                        disabled={players.isPending || players.isError}
                                        onClick={() => setOpenSeat(index)}
                                    >
                                        {occupant ? occupant.name : t('tichu.newGame.emptySeat')}
                                        {occupant?.kind === 'guest' ? (
                                            <Badge variant="muted">{t('players.guestLabel')}</Badge>
                                        ) : null}
                                    </Button>
                                );
                            })}
                        </section>
                    );
                })}
            </div>
            {openSeat !== null ? (
                <SeatSheet
                    open
                    onOpenChange={(open) => {
                        if (!open) setOpenSeat(null);
                    }}
                    slug={slug}
                    title={fillPlaceholders(t('players.sheet.seatTitle'), {
                        team: String(seatLabel(openSeat).team),
                        seat: String(seatLabel(openSeat).seat),
                    })}
                    players={playersOfSeat(openSeat)}
                    allPlayers={allPlayers}
                    guestNames={guestNamesOfOtherSeats(openSeat)}
                    current={seats[openSeat] ?? null}
                    onPick={(participant) => {
                        onSeatsChange(withSeat(seats, openSeat, participant));
                        setOpenSeat(null);
                    }}
                    onClear={() => {
                        onSeatsChange(withSeat(seats, openSeat, null));
                        setOpenSeat(null);
                    }}
                />
            ) : null}
        </>
    );
}
