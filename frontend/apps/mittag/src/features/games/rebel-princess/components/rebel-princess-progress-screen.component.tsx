import { useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate } from '@tanstack/react-router';
import { Badge, type BadgeProps } from '@tichu/ui/badge.tsx';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { toast } from '@tichu/ui/sonner.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { useState } from 'react';

import { participantOfSeat } from '@/domain/play.domain.ts';
import type {
    RebelPrincessPlay,
    RebelPrincessPlayStatus,
    RebelPrincessStanding,
} from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import {
    PLAY_ACTION_ICON,
    PLAY_ACTION_LABEL,
    type PlayAction,
} from '@/features/games/rebel-princess/play-action.ts';
import {
    clearRoundDraft,
    clearRoundCorrectionDrafts,
    rebelPrincessRoundDraftKey,
} from '@/features/games/rebel-princess/round-draft.ts';
import { ROUND_CARD_NAMES } from '@/features/games/rebel-princess/rebel-princess-names.ts';
import {
    useDeleteRebelPrincessRound,
    useDiscardRebelPrincessPlay,
    useFinishRebelPrincessPlay,
    useRebelPrincessPlayQuery,
    useReopenRebelPrincessPlay,
} from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { ActionMenu, type ActionConfirmation } from '@/shared/components/action-menu.component.tsx';
import { ConfirmDialog } from '@/shared/components/confirm-dialog.component.tsx';
import { rebelPrincessPlayQueryKey } from '@/shared/constants/query-keys.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { CircleAccess } from '@/vocabulary/circle-access.enum.ts';

/** The badge tone of each Play status. */
const STATUS_BADGE: Record<RebelPrincessPlayStatus, BadgeProps['variant']> = {
    RUNNING: 'secondary',
    FINISHED: 'success',
    ABANDONED: 'muted',
};

/** The Play is usually five Rounds; the menu offers Finish from the fifth Round on. */
const FINISH_AFTER_ROUNDS = 5;

/** What each action's confirmation says and what the toast reports; the button reads `PLAY_ACTION_LABEL`. */
const CONFIRMATION: Record<PlayAction, ActionConfirmation> = {
    finish: {
        title: 'rebelPrincess.progress.finishTitle',
        description: 'rebelPrincess.progress.finishDescription',
        destructive: false,
        done: 'rebelPrincess.progress.finishedToast',
    },
    discard: {
        title: 'rebelPrincess.progress.discardTitle',
        description: 'rebelPrincess.progress.discardDescription',
        destructive: true,
        done: 'rebelPrincess.progress.abandonedToast',
    },
    reopen: {
        title: 'rebelPrincess.progress.reopenTitle',
        description: 'rebelPrincess.progress.reopenDescription',
        destructive: false,
        done: 'rebelPrincess.progress.reopenedToast',
    },
};

/**
 * The confirmation's text: discarding a Play with no Round deletes it, which the dialog says; every
 * other action reads `CONFIRMATION`.
 */
function descriptionOf(action: PlayAction, play: RebelPrincessPlay): TranslationKey {
    if (action === 'discard' && play.rounds.length === 0) {
        return 'rebelPrincess.progress.discardEmptyDescription';
    }
    return CONFIRMATION[action].description;
}

/** The progress screen of a Rebel Princess Play: its Round count, its standings, its Rounds and the Play's actions. Gated like the Circle home. */
export function RebelPrincessProgressScreen({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>
            {(view) => (
                <RebelPrincessProgressStep slug={slug} playId={playId} access={view.access} />
            )}
        </CircleGate>
    );
}

function RebelPrincessProgressStep({
    slug,
    playId,
    access,
}: {
    slug: string;
    playId: string;
    access: CircleAccess;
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

    return <PlayView slug={slug} playId={playId} access={access} play={play.data} />;
}

/** The standings' rows: ranked participants first, lowest average first; unranked ones follow in seat order. */
function standingRows(play: RebelPrincessPlay) {
    const rows = play.participants.map((seat) => {
        const standing: RebelPrincessStanding | null =
            play.standings.find((entry) => entry.seat === seat.seat) ?? null;
        return { seat: seat.seat, participant: seat.participant, standing };
    });
    return rows.sort((a, b) => {
        if (a.standing === null || b.standing === null) {
            return Number(a.standing === null) - Number(b.standing === null) || a.seat - b.seat;
        }
        return a.standing.average - b.standing.average || a.seat - b.seat;
    });
}

function PlayView({
    slug,
    playId,
    access,
    play,
}: {
    slug: string;
    playId: string;
    access: CircleAccess;
    play: RebelPrincessPlay;
}) {
    const { t, locale } = useI18n();
    const navigate = useNavigate();
    const queryClient = useQueryClient();
    const running = play.status === 'RUNNING';
    const [confirming, setConfirming] = useState<PlayAction | null>(null);
    const [deleting, setDeleting] = useState<number | null>(null);
    const [failure, setFailure] = useState<unknown>(null);

    const finish = useFinishRebelPrincessPlay(slug, playId);
    const discard = useDiscardRebelPrincessPlay(slug, playId);
    const reopen = useReopenRebelPrincessPlay(slug, playId);
    const deleteRound = useDeleteRebelPrincessRound(slug, playId);
    const actions = { finish, discard, reopen };

    const nameOfSeat = (seat: number) => participantOfSeat(play, seat)?.name ?? '';
    const averageText = (average: number) =>
        average.toLocaleString(locale, { minimumFractionDigits: 1, maximumFractionDigits: 1 });
    // The Rounds come oldest first from the server; the screen lists the newest first.
    const roundsNewestFirst = [...play.rounds].reverse();

    /** A failed change is shown and the Play is fetched again, so the screen shows what stands. */
    const fail = (error: unknown) => {
        setFailure(error);
        void queryClient.invalidateQueries({ queryKey: rebelPrincessPlayQueryKey(slug, playId) });
    };

    /** Drops the Play's unsaved drafts: its next Round's, and every Round correction's. */
    const clearPlayDrafts = () => {
        clearRoundDraft(rebelPrincessRoundDraftKey(slug, playId));
        clearRoundCorrectionDrafts(slug, playId);
    };

    /** A Play with no Round was discarded by its discard: Home opens, the Play and its drafts are gone. */
    const playDeleted = () => {
        clearPlayDrafts();
        toast(t('rebelPrincess.progress.discardedToast'));
        void navigate({ to: '/c/$slug', params: { slug } });
    };

    /**
     * Runs one menu action. Each one moves the Play out of the state its drafts were seeded from — it
     * ends, or a finished one runs again — so the Play's drafts go with it.
     */
    const run = (action: PlayAction) => {
        setFailure(null);
        actions[action].mutate(undefined, {
            onSuccess: (result) => {
                if (result === null) {
                    playDeleted();
                    return;
                }
                clearPlayDrafts();
                toast(t(CONFIRMATION[action].done));
            },
            onError: fail,
            onSettled: () => setConfirming(null),
        });
    };

    /**
     * Deletes one Round after its confirmation. The Rounds after it are renumbered down, so every
     * stored Round correction of the Play is dropped: it would seed the wrong Round now.
     */
    const runDelete = (number: number) => {
        setFailure(null);
        deleteRound.mutate(number, {
            onSuccess: () => {
                clearRoundCorrectionDrafts(slug, playId);
                toast(t('rebelPrincess.progress.roundDeletedToast'));
            },
            onError: fail,
            onSettled: () => setDeleting(null),
        });
    };

    // Finish is offered from the fifth Round on: as a button of its own here, and in the menu below.
    // Discard ends a running Play; Reopen is Owner-only.
    const finishOffered = running && play.rounds.length >= FINISH_AFTER_ROUNDS;
    const menuItems: PlayAction[] = running
        ? finishOffered
            ? ['finish', 'discard']
            : ['discard']
        : access === CircleAccess.OWNER
          ? ['reopen']
          : [];

    return (
        <section className="flex flex-col gap-6">
            <div className="flex items-start justify-between gap-3">
                <header className="flex flex-wrap items-center gap-3">
                    <h1 className="text-2xl font-semibold">
                        {fillPlaceholders(t('rebelPrincess.progress.roundCount'), {
                            count: String(play.rounds.length),
                        })}
                    </h1>
                    <Badge variant={STATUS_BADGE[play.status]}>
                        {t(`rebelPrincess.progress.status.${play.status}`)}
                    </Badge>
                    {running ? (
                        <Link
                            to="/c/$slug/rebel-princess/$playId/round"
                            params={{ slug, playId: play.playId }}
                            className={cn(buttonVariants({ size: 'touch' }), 'w-fit')}
                        >
                            {t('rebelPrincess.progress.nextRound')}
                        </Link>
                    ) : null}
                </header>
                <ActionMenu
                    labelKey="rebelPrincess.progress.menu"
                    items={menuItems}
                    icons={PLAY_ACTION_ICON}
                    labels={PLAY_ACTION_LABEL}
                    onChoose={setConfirming}
                />
            </div>

            {finishOffered ? (
                <Button
                    type="button"
                    className="h-14 w-full text-lg font-semibold"
                    onClick={() => setConfirming('finish')}
                >
                    {t('rebelPrincess.progress.finish')}
                </Button>
            ) : null}

            <ol aria-label={t('rebelPrincess.progress.standings')} className="flex flex-col gap-2">
                {standingRows(play).map(({ seat, participant, standing }) => (
                    <li
                        key={seat}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-md border p-3"
                    >
                        <span className="flex items-center gap-2 font-medium">
                            {participant.name}
                            {participant.kind === 'guest' ? (
                                <Badge variant="muted">{t('players.guestLabel')}</Badge>
                            ) : null}
                        </span>
                        {standing === null ? (
                            <span className="text-sm text-muted-foreground">
                                {t('rebelPrincess.progress.noRound')}
                            </span>
                        ) : (
                            <span className="flex gap-3 text-sm">
                                <span>
                                    {fillPlaceholders(t('rebelPrincess.progress.total'), {
                                        total: String(standing.total),
                                    })}
                                </span>
                                <span className="font-semibold">
                                    {fillPlaceholders(t('rebelPrincess.progress.average'), {
                                        average: averageText(standing.average),
                                    })}
                                </span>
                            </span>
                        )}
                    </li>
                ))}
            </ol>

            <ol aria-label={t('rebelPrincess.progress.rounds')} className="flex flex-col gap-2">
                {roundsNewestFirst.map((round) => (
                    <li key={round.number} className="flex flex-col gap-1 rounded-md border p-3">
                        <span className="font-medium">
                            {fillPlaceholders(t('rebelPrincess.progress.roundNumber'), {
                                number: String(round.number),
                            })}
                            {' · '}
                            {t(ROUND_CARD_NAMES[round.card])}
                        </span>
                        <span className="text-sm text-muted-foreground">
                            {round.seats
                                .map((seat) =>
                                    fillPlaceholders(t('rebelPrincess.progress.proposals'), {
                                        name: nameOfSeat(seat.seat),
                                        proposals: String(seat.proposals),
                                    }),
                                )
                                .join(' · ')}
                        </span>
                        {running ? (
                            <span className="flex flex-wrap gap-4 pt-1">
                                <Link
                                    to="/c/$slug/rebel-princess/$playId/round/$number"
                                    params={{
                                        slug,
                                        playId: play.playId,
                                        number: String(round.number),
                                    }}
                                    className={cn(buttonVariants({ variant: 'link' }), 'w-fit p-0')}
                                >
                                    {t('rebelPrincess.progress.correctRound')}
                                </Link>
                                <button
                                    type="button"
                                    className="text-sm font-medium text-destructive underline-offset-4 hover:underline"
                                    onClick={() => setDeleting(round.number)}
                                >
                                    {t('rebelPrincess.progress.deleteRound')}
                                </button>
                            </span>
                        ) : null}
                    </li>
                ))}
            </ol>

            {failure !== null ? (
                <p role="alert" className="text-sm text-destructive">
                    {localizedErrorMessage(failure, t)}
                </p>
            ) : null}
            {confirming !== null ? (
                <ConfirmDialog
                    titleKey={CONFIRMATION[confirming].title}
                    descriptionKey={descriptionOf(confirming, play)}
                    confirmLabelKey={PLAY_ACTION_LABEL[confirming]}
                    destructive={CONFIRMATION[confirming].destructive}
                    disabled={actions[confirming].isPending}
                    onConfirm={() => run(confirming)}
                    onCancel={() => setConfirming(null)}
                />
            ) : null}
            {deleting !== null ? (
                <ConfirmDialog
                    titleKey="rebelPrincess.progress.deleteRoundTitle"
                    descriptionKey="rebelPrincess.progress.deleteRoundDescription"
                    confirmLabelKey="rebelPrincess.progress.deleteRound"
                    destructive
                    disabled={deleteRound.isPending}
                    onConfirm={() => runDelete(deleting)}
                    onCancel={() => setDeleting(null)}
                />
            ) : null}
        </section>
    );
}
