import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { useId, useState } from 'react';

import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { carriedPrincesses } from '@/features/games/rebel-princess/round-carry-over.ts';
import {
    clearRoundDraft,
    readRoundDraft,
    rebelPrincessRoundDraftKey,
    writeRoundDraft,
    type RoundDraft,
} from '@/features/games/rebel-princess/round-draft.ts';
import { proposalRange } from '@/features/games/rebel-princess/round-card-rules.ts';
import {
    ROUND_CARD_NAMES,
    PRINCESS_NAMES,
} from '@/features/games/rebel-princess/rebel-princess-names.ts';
import {
    useRebelPrincessPlayQuery,
    useRecordRebelPrincessRound,
} from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { ApiError } from '@/shared/api/api-error.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { PRINCESSES, type Princess } from '@/vocabulary/princess.enum.ts';
import { ROUND_CARDS, type RoundCard } from '@/vocabulary/round-card.enum.ts';

const SELECT_CLASS =
    'flex h-9 w-full rounded-md border border-input bg-card px-3 py-1 text-sm shadow-sm focus-visible:ring-2 focus-visible:outline-none';

/** Whole numbers only, negatives included: Proposals may be negative (for example Secret Bid). */
const isWhole = (text: string) => /^-?\d+$/.test(text.trim());

/**
 * The entry of the next Round of a running Play: the Round Card, each seat's Proposals and Princess,
 * with a live sum check against the card's range. Gated like the Circle home.
 */
export function RoundEntry({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>{() => <RoundEntryStep slug={slug} playId={playId} />}</CircleGate>
    );
}

function RoundEntryStep({ slug, playId }: { slug: string; playId: string }) {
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
    return <RoundEntryForm slug={slug} playId={playId} play={play.data} />;
}

function RoundEntryForm({
    slug,
    playId,
    play,
}: {
    slug: string;
    playId: string;
    play: RebelPrincessPlay;
}) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const record = useRecordRebelPrincessRound(slug, playId);
    const draftKey = rebelPrincessRoundDraftKey(slug, playId);
    // The line-up does not change within a Play in this screen, so the Play's participants are the seats.
    const seats = play.participants;
    const cardId = useId();
    const [draft, setDraft] = useState<RoundDraft>(
        () =>
            readRoundDraft(draftKey, seats.length) ?? {
                card: null,
                proposals: seats.map(() => ''),
                princesses: carriedPrincesses(play.rounds, seats.length),
            },
    );

    const update = (next: RoundDraft) => {
        setDraft(next);
        writeRoundDraft(draftKey, next);
    };

    const filled = draft.proposals.every(isWhole);
    const sum = filled ? draft.proposals.reduce((total, text) => total + Number(text), 0) : null;
    const range = draft.card === null ? null : proposalRange(draft.card, seats.length);
    const inRange = sum !== null && range !== null && sum >= range.min && sum <= range.max;
    const canSave = draft.card !== null && filled && inRange && !record.isPending;

    const onSave = async () => {
        if (draft.card === null || !canSave) return;
        const card: RoundCard = draft.card;
        try {
            await record.mutateAsync({
                card,
                seats: seats.map((seat, index) => ({
                    participant: seat.participant,
                    proposals: Number(draft.proposals[index]),
                    princess: draft.princesses[index] ?? null,
                })),
            });
            clearRoundDraft(draftKey);
            await navigate({ to: '/c/$slug/rebel-princess/$playId', params: { slug, playId } });
        } catch {
            // The failure is shown above Save, from the mutation's error.
        }
    };

    const errorMessage = (() => {
        if (!record.isError) return undefined;
        // A Round the rules refuse is a Proposal-sum problem on this screen, not a Tichu score problem.
        if (record.error instanceof ApiError && record.error.code === 'GAME_INVALID') {
            return t('error.roundInvalid');
        }
        return localizedErrorMessage(record.error, t);
    })();

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">
                {fillPlaceholders(t('rebelPrincess.round.title'), {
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
                    value={draft.card ?? ''}
                    onChange={(event) =>
                        update({
                            ...draft,
                            card: ROUND_CARDS.find((card) => card === event.target.value) ?? null,
                        })
                    }
                >
                    <option value="">{t('rebelPrincess.round.cardPick')}</option>
                    {ROUND_CARDS.map((card) => (
                        <option key={card} value={card}>
                            {t(ROUND_CARD_NAMES[card])}
                        </option>
                    ))}
                </select>
            </div>

            <ol className="flex flex-col gap-4">
                {seats.map((seat, index) => {
                    const name = seat.participant.name;
                    const princessId = `princess-${index}`;
                    return (
                        <li key={seat.seat} className="flex flex-col gap-2 rounded-md border p-3">
                            <FormField
                                id={`proposals-${index}`}
                                label={fillPlaceholders(t('rebelPrincess.round.proposals'), {
                                    name,
                                })}
                                type="number"
                                inputMode="numeric"
                                value={draft.proposals[index] ?? ''}
                                onChange={(event) =>
                                    update({
                                        ...draft,
                                        proposals: draft.proposals.map((text, other) =>
                                            other === index ? event.target.value : text,
                                        ),
                                    })
                                }
                            />
                            <div className="flex flex-col gap-1.5">
                                <label htmlFor={princessId} className="text-sm font-medium">
                                    {fillPlaceholders(t('rebelPrincess.round.princess'), { name })}
                                </label>
                                <select
                                    id={princessId}
                                    className={SELECT_CLASS}
                                    value={draft.princesses[index] ?? ''}
                                    onChange={(event) =>
                                        update({
                                            ...draft,
                                            princesses: draft.princesses.map((princess, other) =>
                                                other === index
                                                    ? (PRINCESSES.find(
                                                          (value) => value === event.target.value,
                                                      ) ?? null)
                                                    : princess,
                                            ),
                                        })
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
                <Button type="button" size="touch" disabled={!canSave} onClick={onSave}>
                    {t('rebelPrincess.round.save')}
                </Button>
            </div>
        </section>
    );
}
