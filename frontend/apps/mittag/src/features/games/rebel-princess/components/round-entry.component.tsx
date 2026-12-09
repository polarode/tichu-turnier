import { zodResolver } from '@hookform/resolvers/zod';
import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { Input } from '@tichu/ui/input.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import {
    Select,
    SelectContent,
    SelectItem,
    SelectTrigger,
    SelectValue,
} from '@tichu/ui/select.tsx';
import { Crown, Info, X, type LucideIcon } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useFieldArray, useForm, useWatch } from 'react-hook-form';

import { participantOfSeat, type Participant } from '@/domain/play.domain.ts';
import type { RebelPrincessPlay, RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { PrincessPicker } from '@/features/games/rebel-princess/components/princess-picker.component.tsx';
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
    proposalOf,
    proposalSum,
    roundFormSchema,
} from '@/features/games/rebel-princess/round-form.ts';
import { proposalRange } from '@/features/games/rebel-princess/round-card-rules.ts';
import { roundCardRuleText } from '@/features/games/rebel-princess/round-card-rule-texts.ts';
import {
    princessLabelKey,
    roundCardLabel,
} from '@/features/games/rebel-princess/rebel-princess-names.ts';
import {
    useCorrectRebelPrincessRound,
    useRebelPrincessPlayQuery,
    useRecordRebelPrincessRound,
} from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { SeatSheet } from '@/features/players/components/seat-sheet.component.tsx';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { ActionMenu } from '@/shared/components/action-menu.component.tsx';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { ApiError } from '@/shared/api/api-error.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { ROUND_CARDS } from '@/vocabulary/round-card.enum.ts';

/** The id that ties the Round Card picker to its label, which is read out but not shown. */
const CARD_PICKER_ID = 'rebel-princess-round-card';

/** What a seat's ⋮ menu offers: the Princess behind it, and giving the seat up. */
type SeatAction = 'princess' | 'remove';

const SEAT_ACTIONS: readonly SeatAction[] = ['princess', 'remove'];

const SEAT_ACTION_ICON: Record<SeatAction, LucideIcon> = { princess: Crown, remove: X };

const SEAT_ACTION_LABEL: Record<SeatAction, TranslationKey> = {
    princess: 'rebelPrincess.round.changePrincess',
    remove: 'rebelPrincess.round.removeSeat',
};

/** The seat actions the screen offers but cannot run: no Princess without an occupant, no seat below the minimum. */
function seatActionsOutOfReach(occupant: Participant | null, seatCount: number): SeatAction[] {
    const outOfReach: SeatAction[] = [];
    if (occupant === null) outOfReach.push('princess');
    if (seatCount <= MIN_SEATS) outOfReach.push('remove');
    return outOfReach;
}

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
            beschiss: round.beschiss,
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
        beschiss: false,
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
    const { t, locale } = useI18n();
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
    const beschiss = useWatch({ control: form.control, name: 'beschiss' });
    const cardRule = roundCardRuleText(card, locale);
    const [cardRuleOpen, setCardRuleOpen] = useState(false);
    const [openSeat, setOpenSeat] = useState<number | null>(null);
    const [princessSeat, setPrincessSeat] = useState<number | null>(null);

    // The stored draft follows the form, so a reload restores what was typed.
    useEffect(() => {
        writeRoundDraft(draftKey, { card, beschiss, seats });
    }, [draftKey, card, beschiss, seats]);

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
            beschiss: values.beschiss,
            seats: values.seats.map((seat) => ({
                participant: seat.participant as Participant,
                // The schema has already refused a text that is not a whole number.
                proposals: proposalOf(seat.proposals) ?? 0,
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

    /** The label of a seat's Proposals field: by the occupant's name, or by the seat number while it is empty. */
    const proposalsLabel = (name: string | undefined, index: number) =>
        name !== undefined
            ? fillPlaceholders(t('rebelPrincess.round.proposals'), { name })
            : fillPlaceholders(t('rebelPrincess.round.proposalsSeat'), {
                  seat: String(index + 1),
              });

    return (
        <form onSubmit={onSave} noValidate className="flex flex-col gap-4">
            <div className="flex items-center justify-between gap-3">
                <h1 className="text-2xl font-semibold">
                    {correcting
                        ? fillPlaceholders(t('rebelPrincess.round.correctTitle'), {
                              n: String(round.number),
                          })
                        : fillPlaceholders(t('rebelPrincess.round.title'), {
                              n: String(play.rounds.length + 1),
                          })}
                </h1>
                <div className="flex items-center gap-1">
                    <label htmlFor={CARD_PICKER_ID} className="sr-only">
                        {t('rebelPrincess.round.card')}
                    </label>
                    <Select
                        value={card ?? ''}
                        onValueChange={(value) =>
                            form.setValue(
                                'card',
                                ROUND_CARDS.find((roundCard) => roundCard === value) ?? null,
                                { shouldValidate: true },
                            )
                        }
                    >
                        <SelectTrigger id={CARD_PICKER_ID} className="w-44">
                            <SelectValue
                                className="min-w-0 truncate"
                                placeholder={t('rebelPrincess.round.cardPick')}
                            />
                        </SelectTrigger>
                        <SelectContent>
                            {ROUND_CARDS.map((roundCard) => (
                                <SelectItem key={roundCard} value={roundCard}>
                                    {roundCardLabel(roundCard, t)}
                                </SelectItem>
                            ))}
                        </SelectContent>
                    </Select>
                    {/* Offered only for a card whose rule is written in this language. */}
                    {cardRule !== null ? (
                        <button
                            type="button"
                            aria-label={t('rebelPrincess.round.cardRule')}
                            aria-expanded={cardRuleOpen}
                            onClick={() => setCardRuleOpen((open) => !open)}
                            className={buttonVariants({ variant: 'ghost', size: 'icon' })}
                        >
                            <Info aria-hidden="true" className="size-5" />
                        </button>
                    ) : null}
                </div>
            </div>

            {cardRule !== null && cardRuleOpen ? (
                <div className="flex flex-col gap-1.5 rounded-md bg-muted px-3 py-2 text-sm text-muted-foreground">
                    {cardRule.split('\n\n').map((paragraph) => (
                        <p key={paragraph}>{paragraph}</p>
                    ))}
                </div>
            ) : null}

            <ol
                aria-label={t('rebelPrincess.round.seats')}
                className="divide-y divide-border rounded-lg border border-border bg-card"
            >
                {seatFields.fields.map((field, index) => {
                    const seat = seats[index];
                    const occupant = seat?.participant ?? null;
                    const name = occupant?.name;
                    return (
                        <li key={field.id} className="flex items-center gap-2 px-3 py-2">
                            <div className="flex min-w-0 flex-1 flex-col">
                                <button
                                    type="button"
                                    className="flex w-fit max-w-full items-center gap-1.5 rounded-sm text-left text-sm font-medium outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50"
                                    disabled={players.isPending || players.isError}
                                    onClick={() => setOpenSeat(index)}
                                >
                                    <span className="truncate">
                                        {occupant
                                            ? occupant.name
                                            : t('rebelPrincess.round.emptySeat')}
                                    </span>
                                    {occupant?.kind === 'guest' ? (
                                        <Badge variant="muted" className="shrink-0">
                                            {t('players.guestLabel')}
                                        </Badge>
                                    ) : null}
                                </button>
                                <span className="truncate text-xs text-muted-foreground">
                                    {t(princessLabelKey(seat?.princess ?? null))}
                                </span>
                            </div>
                            <Input
                                {...form.register(`seats.${index}.proposals`)}
                                aria-label={proposalsLabel(name, index)}
                                type="number"
                                inputMode="numeric"
                                // A number field steps its value when the wheel turns over it while
                                // focused. Blurring hands the wheel back to the page, so a Proposal
                                // never changes by accident on the way down the form.
                                onWheel={(event) => event.currentTarget.blur()}
                                className="h-11 w-20 shrink-0 text-right text-lg tabular-nums [appearance:textfield] [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:appearance-none"
                                disabled={occupant === null}
                            />
                            <ActionMenu
                                labelKey="rebelPrincess.round.seatMenu"
                                labelValues={{ seat: String(index + 1) }}
                                items={SEAT_ACTIONS}
                                icons={SEAT_ACTION_ICON}
                                labels={SEAT_ACTION_LABEL}
                                disabled={seatActionsOutOfReach(occupant, seats.length)}
                                onChoose={(action) => {
                                    if (action === 'princess') setPrincessSeat(index);
                                    else seatFields.remove(index);
                                }}
                            />
                        </li>
                    );
                })}
            </ol>

            <p className="text-sm font-medium">
                {sum !== null && range !== null ? (
                    <span
                        className={
                            sum >= range.min && sum <= range.max
                                ? 'text-success'
                                : 'text-destructive'
                        }
                    >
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
                    </span>
                ) : (
                    <span className="text-muted-foreground">
                        {t('rebelPrincess.round.cardPick')}
                    </span>
                )}
            </p>
            <FormAlert message={errorMessage} />
            <div className="flex flex-wrap items-center justify-between gap-2">
                <Button
                    type="button"
                    variant="ghost"
                    size="touch"
                    disabled={seats.length >= MAX_SEATS}
                    onClick={() =>
                        seatFields.append({ participant: null, proposals: '', princess: null })
                    }
                >
                    {t('rebelPrincess.round.addSeat')}
                </Button>
                <div className="flex items-center gap-2">
                    <Button
                        type="button"
                        size="touch"
                        variant={beschiss ? 'destructive' : 'outline'}
                        aria-pressed={beschiss}
                        onClick={() =>
                            form.setValue('beschiss', !beschiss, { shouldValidate: true })
                        }
                    >
                        {t(beschiss ? 'rebelPrincess.beschiss.pressed' : 'rebelPrincess.beschiss')}
                    </Button>
                    <Button type="submit" size="touch" disabled={!canSave}>
                        {correcting
                            ? t('rebelPrincess.round.saveChanges')
                            : t('rebelPrincess.round.save')}
                    </Button>
                </div>
            </div>
            <Link
                to="/c/$slug/rebel-princess/$playId"
                params={{ slug, playId }}
                className={cn(buttonVariants({ variant: 'link' }), 'w-fit text-sm')}
            >
                {t('rebelPrincess.round.backToPlay')}
            </Link>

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

            {princessSeat !== null ? (
                <PrincessPicker
                    open
                    onOpenChange={(open) => {
                        if (!open) setPrincessSeat(null);
                    }}
                    title={fillPlaceholders(t('rebelPrincess.round.princess'), {
                        name: seats[princessSeat]?.participant?.name ?? '',
                    })}
                    current={seats[princessSeat]?.princess ?? null}
                    onPick={(princess) => {
                        form.setValue(`seats.${princessSeat}.princess`, princess, {
                            shouldValidate: true,
                        });
                        setPrincessSeat(null);
                    }}
                />
            ) : null}
        </form>
    );
}
