import { useNavigate } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { Button } from '@tichu/ui/button.tsx';
import { useState } from 'react';

import type { Participant } from '@/domain/play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { useStartRebelPrincessPlay } from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { SeatSheet } from '@/features/players/components/seat-sheet.component.tsx';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** A Rebel Princess Play takes 3 to 6 seats; a new one opens with 4 empty seats. */
const MIN_SEATS = 3;
const MAX_SEATS = 6;
const START_SEATS = 4;

/** The New Rebel Princess Play screen: a flat seat list of 3 to 6 seats, gated like the Circle home. */
export function NewRebelPrincessPlay({ slug }: { slug: string }) {
    return <CircleGate slug={slug}>{() => <NewPlayStep slug={slug} />}</CircleGate>;
}

function NewPlayStep({ slug }: { slug: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const players = usePlayersQuery(slug);
    const start = useStartRebelPrincessPlay(slug);
    const [seats, setSeats] = useState<(Participant | null)[]>(() =>
        Array.from({ length: START_SEATS }, () => null),
    );
    const [openSeat, setOpenSeat] = useState<number | null>(null);

    const allPlayers = players.data ?? [];
    const filled = seats.filter((seat): seat is Participant => seat !== null);
    const complete = filled.length === seats.length;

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

    const setSeat = (index: number, value: Participant | null) => {
        setSeats((current) => current.map((seated, other) => (other === index ? value : seated)));
    };

    const submit = async () => {
        if (!complete) return;
        try {
            const play = await start.mutateAsync({ seats: filled });
            await navigate({
                to: '/c/$slug/rebel-princess/$playId',
                params: { slug, playId: play.playId },
            });
        } catch {
            // The failure is shown above Start, from the mutation's error.
        }
    };

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('rebelPrincess.newPlay.title')}</h1>
            <FormAlert
                message={start.isError ? localizedErrorMessage(start.error, t) : undefined}
            />
            <ol aria-label={t('rebelPrincess.newPlay.seats')} className="flex flex-col gap-2">
                {seats.map((occupant, index) => (
                    <li key={index}>
                        <Button
                            type="button"
                            variant="outline"
                            size="touch"
                            className="w-full justify-between"
                            disabled={players.isPending || players.isError}
                            onClick={() => setOpenSeat(index)}
                        >
                            {occupant ? occupant.name : t('rebelPrincess.newPlay.emptySeat')}
                            {occupant?.kind === 'guest' ? (
                                <Badge variant="muted">{t('players.guestLabel')}</Badge>
                            ) : null}
                        </Button>
                    </li>
                ))}
            </ol>
            <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex gap-2">
                    <Button
                        type="button"
                        variant="outline"
                        size="touch"
                        disabled={seats.length >= MAX_SEATS}
                        onClick={() => setSeats((current) => [...current, null])}
                    >
                        {t('rebelPrincess.newPlay.addSeat')}
                    </Button>
                    <Button
                        type="button"
                        variant="outline"
                        size="touch"
                        disabled={seats.length <= MIN_SEATS}
                        onClick={() => setSeats((current) => current.slice(0, -1))}
                    >
                        {t('rebelPrincess.newPlay.removeSeat')}
                    </Button>
                </div>
                <Button
                    type="button"
                    size="touch"
                    disabled={!complete || start.isPending}
                    onClick={submit}
                >
                    {t('rebelPrincess.newPlay.start')}
                </Button>
            </div>
            {openSeat !== null ? (
                <SeatSheet
                    open
                    onOpenChange={(open) => {
                        if (!open) setOpenSeat(null);
                    }}
                    slug={slug}
                    title={fillPlaceholders(t('rebelPrincess.newPlay.seatTitle'), {
                        seat: String(openSeat + 1),
                    })}
                    players={playersOfSeat(openSeat)}
                    allPlayers={allPlayers}
                    guestNames={guestNamesOfOtherSeats(openSeat)}
                    current={seats[openSeat] ?? null}
                    onPick={(participant) => {
                        setSeat(openSeat, participant);
                        setOpenSeat(null);
                    }}
                    onClear={() => {
                        setSeat(openSeat, null);
                        setOpenSeat(null);
                    }}
                />
            ) : null}
        </section>
    );
}
