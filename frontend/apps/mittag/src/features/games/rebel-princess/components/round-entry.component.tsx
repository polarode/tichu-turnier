import { zodResolver } from '@hookform/resolvers/zod';
import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { X } from 'lucide-react';
import { useEffect, useId, useState } from 'react';
import { useFieldArray, useForm, useWatch } from 'react-hook-form';

import { participantOfSeat, type Participant } from '@/domain/play.domain.ts';
import type { RebelPrincessPlay, RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import {
    carriedPrincessOf,
    carriedPrincesses,
} from '@/features/games/rebel-princess/round-carry-over.ts';
import {
    clearRoundDraft,
    readRoundDraft,
    rebelPrincessRoundDraftKey,
    rebelPrincessRoundCorrectionDraftKey,
    writeRoundDraft,
    type RoundDraft,
} from '@/features/games/rebel-princess/round-draft.ts';
import {
    MAX_SEATS,
    MIN_SEATS,
    proposalSum,
    roundFormSchema,
} from '@/features/games/rebel-princess/round-form.ts';
import { proposalRange } from '@/features/games/rebel-princess/round-card-rules.ts';
import {
    ROUND_CARD_NAMES,
    PRINCESS_NAMES,
} from '@/features/games/rebel-princess/rebel-princess-names.ts';
import {
    useCorrectRebelPrincessRound,
    useRebelPrincessPlayQuery,
    useRecordRebelPrincessRound,
} from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { SeatSheet } from '@/features/players/components/seat-sheet.component.tsx';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { ApiError } from '@/shared/api/api-error.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { PRINCESSES, type Princess } from '@/vocabulary/princess.enum.ts';
import { ROUND_CARDS } from '@/vocabulary/round-card.enum.ts';

const SELECT_CLASS =
    'flex h-9 w-full rounded-md border border-input bg-card px-3 py-1 text-sm shadow-sm focus-visible:ring-2 focus-visible:outline-none';

/**
 * The entry of a Round of a running Play: without `number`, the next Round to record; with `number`,
 * the stored Round to correct. Both take the Round Card, each seat's Proposals and Princess, with a
 * live sum check against the card's range, and both let the table change the line-up. Gated like the
 * Circle home.
 */
export function RoundEntry({
    slug,
    playId,
    number,
}: {
    slug: string;
    playId: string;
    number?: number;
}) {
    return (
        <CircleGate slug={slug}>
            {() => <RoundEntryStep slug={slug} playId={playId} number={number} />}
        </CircleGate>
    );
}

function RoundEntryStep({
    slug,
    playId,
    number,
}: {
    slug: string;
    playId: string;
    number?: number;
}) {
    const { t } = useI18n();
    const play = useRebelPrincessPlayQuery(slug, playId);

    if (play.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (play.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(play.error, t)}
            </p>
        );
    }
    if (play.data.status !== 'RUNNING') {
        return <Navigate to="/c/$slug/rebel-princess/$playId" params={{ slug, playId }} replace />;
    }
    const round =
        number === undefined
            ? undefined
            : (play.data.rounds.find((entry) => entry.number === number) ?? undefined);
    if (number !== undefined && round === undefined) {
        return <Navigate to="/c/$slug/rebel-princess/$playId" params={{ slug, playId }} replace />;
    }
    return <RoundEntryForm slug={slug} playId={playId} play={play.data} round={round} />;
}

/** The draft a Round starts with: the stored Round when correcting, else the Play's line-up with each seat's carried Princess. */
function seedDraft(play: RebelPrincessPlay, round: RebelPrincessRound | undefined): RoundDraft {
    if (round !== undefined) {
        const roundSeats = [...round.seats].sort((a, b) => a.seat - b.seat);
        return {
            card: round.card,
            seats: roundSeats.map((seat) => ({
                participant: participantOfSeat(play, seat.seat) ?? null,
                proposals: String(seat.proposals),
                princess: seat.princess,
            })),
        };
    }
    const participants = play.participants.map((entry) => entry.participant);
    const carried = carriedPrincesses(play, participants);
    return {
        card: null,
        seats: participants.map((participant, index) => ({
            participant,
            proposals: '',
            princess: carried[index] ?? null,
        })),
    };
}

function RoundEntryForm({
    slug,
    playId,
    play,
    round,
}: {
    slug: string;
    playId: string;
    play: RebelPrincessPlay;
    round?: RebelPrincessRound;
}) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const players = usePlayersQuery(slug);
    const record = useRecordRebelPrincessRound(slug, playId);
    const correct = useCorrectRebelPrincessRound(slug, playId);
    // Without a stored Round the next one is recorded; with one, that Round is corrected.
    const correcting = round !== undefined;
    const saving = correcting ? correct : record;
    const draftKey = correcting
        ? rebelPrincessRoundCorrectionDraftKey(slug, playId, round.number)
        : rebelPrincessRoundDraftKey(slug, playId);
    const form = useForm<RoundDraft>({
        defaultValues: readRoundDraft(draftKey) ?? seedDraft(play, round),
        resolver: zodResolver(roundFormSchema),
        mode: 'onChange',
    });
    const seatFields = useFieldArray({ control: form.control, name: 'seats' });
    const seats = useWatch({ control: form.control, name: 'seats' });
    const card = useWatch({ control: form.control, name: 'card' });
    const [openSeat, setOpenSeat] = useState<number | null>(null);

    // The stored draft follows the form, so a reload restores what was typed.
    useEffect(() => {
        writeRoundDraft(draftKey, { card, seats });
    }, [draftKey, card, seats]);

    // A seeded draft may already be complete, so the first validation runs on mount.
    useEffect(() => {
        void form.trigger();
    }, [form]);

    const allPlayers = players.data ?? [];

    /** Seats a participant in one seat; the Princess belongs to the participant, so the seat takes the new occupant's carried one. */
    const setSeat = (index: number, participant: Participant | null) => {
        form.setValue(`seats.${index}.participant`, participant, { shouldValidate: true });
        form.setValue(`seats.${index}.princess`, carriedPrincessOf(play, participant), {
            shouldValidate: true,
        });
    };

    const playersOfSeat = (index: number) =>
        allPlayers.filter(
            (player) =>
                !seats.some(
                    (seat, other) =>
                        other !== index &&
                        seat.participant?.kind === 'player' &&
                        seat.participant.playerId === player.id,
                ),
        );

    const guestNamesOfOtherSeats = (index: number) =>
        seats.flatMap((seat, other) =>
            other !== index && seat.participant?.kind === 'guest' ? [seat.participant.name] : [],
        );

    const sum = proposalSum(seats);
    const range = card === null ? null : proposalRange(card, seats.length);
    const canSave = form.formState.isValid && !saving.isPending;

    const onSave = form.handleSubmit(async (values) => {
        if (values.card === null) return;
        const input = {
            card: values.card,
            seats: values.seats.map((seat) => ({
                participant: seat.participant as Participant,
                proposals: Number(seat.proposals.trim()),
                princess: seat.princess,
            })),
        };
        try {
            if (correcting) {
                await correct.mutateAsync({ number: round.number, input });
            } else {
                await record.mutateAsync(input);
            }
            clearRoundDraft(draftKey);
            await navigate({ to: '/c/$slug/rebel-princess/$playId', params: { slug, playId } });
        } catch {
            // The failure is shown above Save, from the mutation's error.
        }
    });

    const errorMessage = (() => {
        if (!saving.isError) return undefined;
        // A Round the rules refuse is a Proposal-sum problem on this screen, not a Tichu score problem.
        if (saving.error instanceof ApiError && saving.error.code === 'GAME_INVALID') {
            return t('error.roundInvalid');
        }
        return localizedErrorMessage(saving.error, t);
    })();

    const cardId = useId();

    /** The label of a seat's field: by the occupant's name, or by the seat number while the seat is empty. */
    const seatLabel = (field: 'proposals' | 'princess', name: string | undefined, index: number) =>
        name !== undefined
            ? fillPlaceholders(t(`rebelPrincess.round.${field}`), { name })
            : fillPlaceholders(t(`rebelPrincess.round.${field}Seat`), { seat: String(index + 1) });

    return (
        <form onSubmit={onSave} noValidate className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">
                {correcting
                    ? fillPlaceholders(t('rebelPrincess.round.correctTitle'), {
                          n: String(round.number),
                      })
                    : fillPlaceholders(t('rebelPrincess.round.title'), {
                          n: String(play.rounds.length + 1),
                      })}
            </h1>
            <div className="flex max-w-md flex-col gap-1.5">
                <label htmlFor={cardId} className="text-sm font-medium">
                    {t('rebelPrincess.round.card')}
                </label>
                <select
                    id={cardId}
                    className={SELECT_CLASS}
                    value={card ?? ''}
                    onChange={(event) =>
                        form.setValue(
                            'card',
                            ROUND_CARDS.find((value) => value === event.target.value) ?? null,
                            { shouldValidate: true },
                        )
                    }
                >
                    <option value="">{t('rebelPrincess.round.cardPick')}</option>
                    {ROUND_CARDS.map((roundCard) => (
                        <option key={roundCard} value={roundCard}>
                            {t(ROUND_CARD_NAMES[roundCard])}
                        </option>
                    ))}
                </select>
            </div>

            <ol aria-label={t('rebelPrincess.round.seats')} className="flex flex-col gap-4">
                {seatFields.fields.map((field, index) => {
                    const seat = seats[index];
                    const occupant = seat?.participant ?? null;
                    const name = occupant?.name;
                    const princessId = `princess-${index}`;
                    return (
                        <li key={field.id} className="flex flex-col gap-2 rounded-md border p-3">
                            <div className="flex items-center gap-2">
                                <Button
                                    type="button"
                                    variant="outline"
                                    size="touch"
                                    className="flex-1 justify-between"
                                    disabled={players.isPending || players.isError}
                                    onClick={() => setOpenSeat(index)}
                                >
                                    {occupant ? occupant.name : t('rebelPrincess.round.emptySeat')}
                                    {occupant?.kind === 'guest' ? (
                                        <Badge variant="muted">{t('players.guestLabel')}</Badge>
                                    ) : null}
                                </Button>
                                <Button
                                    type="button"
                                    variant="ghost"
                                    size="icon"
                                    aria-label={fillPlaceholders(
                                        t('rebelPrincess.round.removeSeat'),
                                        { seat: String(index + 1) },
                                    )}
                                    disabled={seats.length <= MIN_SEATS}
                                    onClick={() => seatFields.remove(index)}
                                >
                                    <X aria-hidden="true" className="size-4" />
                                </Button>
                            </div>
                            <FormField
                                {...form.register(`seats.${index}.proposals`)}
                                id={`proposals-${index}`}
                                label={seatLabel('proposals', name, index)}
                                type="number"
                                inputMode="numeric"
                                disabled={occupant === null}
                            />
                            <div className="flex flex-col gap-1.5">
                                <label htmlFor={princessId} className="text-sm font-medium">
                                    {seatLabel('princess', name, index)}
                                </label>
                                <select
                                    id={princessId}
                                    className={SELECT_CLASS}
                                    disabled={occupant === null}
                                    value={seat?.princess ?? ''}
                                    onChange={(event) =>
                                        form.setValue(
                                            `seats.${index}.princess`,
                                            PRINCESSES.find(
                                                (value) => value === event.target.value,
                                            ) ?? null,
                                            { shouldValidate: true },
                                        )
                                    }
                                >
                                    <option value="">{t('rebelPrincess.round.noPrincess')}</option>
                                    {PRINCESSES.map((princess: Princess) => (
                                        <option key={princess} value={princess}>
                                            {t(PRINCESS_NAMES[princess])}
                                        </option>
                                    ))}
                                </select>
                            </div>
                        </li>
                    );
                })}
            </ol>

            <div className="flex gap-2">
                <Button
                    type="button"
                    variant="outline"
                    size="touch"
                    disabled={seats.length >= MAX_SEATS}
                    onClick={() =>
                        seatFields.append({ participant: null, proposals: '', princess: null })
                    }
                >
                    {t('rebelPrincess.round.addSeat')}
                </Button>
            </div>

            {sum !== null && range !== null ? (
                <p className="text-sm font-medium">
                    {range.min === range.max
                        ? fillPlaceholders(t('rebelPrincess.round.sumExact'), {
                              sum: String(sum),
                              min: String(range.min),
                          })
                        : fillPlaceholders(t('rebelPrincess.round.sumRange'), {
                              sum: String(sum),
                              min: String(range.min),
                              max: String(range.max),
                          })}
                </p>
            ) : null}
            <FormAlert message={errorMessage} />
            <div className="flex flex-wrap items-center justify-between gap-4">
                <Link
                    to="/c/$slug/rebel-princess/$playId"
                    params={{ slug, playId }}
                    className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
                >
                    {t('rebelPrincess.round.backToPlay')}
                </Link>
                <Button type="submit" size="touch" disabled={!canSave}>
                    {correcting
                        ? t('rebelPrincess.round.saveChanges')
                        : t('rebelPrincess.round.save')}
                </Button>
            </div>

            {openSeat !== null ? (
                <SeatSheet
                    open
                    onOpenChange={(open) => {
                        if (!open) setOpenSeat(null);
                    }}
                    slug={slug}
                    title={fillPlaceholders(t('rebelPrincess.round.seatTitle'), {
                        seat: String(openSeat + 1),
                    })}
                    players={playersOfSeat(openSeat)}
                    allPlayers={allPlayers}
                    guestNames={guestNamesOfOtherSeats(openSeat)}
                    current={seats[openSeat]?.participant ?? null}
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
        </form>
    );
}
