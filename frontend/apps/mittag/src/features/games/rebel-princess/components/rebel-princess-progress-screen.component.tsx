import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { toast } from '@tichu/ui/sonner.tsx';
import { Crown } from 'lucide-react';
import { useState } from 'react';

import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { PlayActionBar } from '@/features/games/rebel-princess/components/play-action-bar.component.tsx';
import { PlayRoundCards } from '@/features/games/rebel-princess/components/play-round-cards.component.tsx';
import { PlayStandingsTable } from '@/features/games/rebel-princess/components/play-standings-table.component.tsx';
import {
    PLAY_ACTION_ICON,
    PLAY_ACTION_LABEL,
    type PlayAction,
} from '@/features/games/rebel-princess/play-action.ts';
import { PLAY_STATUS_BADGE } from '@/features/games/rebel-princess/play-status.ts';
import {
    clearRoundDraft,
    clearRoundCorrectionDrafts,
    rebelPrincessRoundDraftKey,
} from '@/features/games/rebel-princess/round-draft.ts';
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
    const { t } = useI18n();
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

    // The menu and the action bar offer Finish once the Play has one Round: the table may end it
    // after any number of Rounds. A Play with none is discarded instead, which deletes it.
    const finishOffered = running && play.rounds.length > 0;
    const menuItems: PlayAction[] = running
        ? finishOffered
            ? ['finish', 'discard']
            : ['discard']
        : access === CircleAccess.OWNER
          ? ['reopen']
          : [];

    return (
        <section className="flex flex-col gap-5">
            <header className="flex flex-col gap-2">
                <div className="flex items-start justify-between gap-3">
                    <h1 className="flex items-center gap-2 text-2xl font-semibold">
                        <Crown aria-hidden="true" className="size-5 text-suit-star" />
                        {t('games.rebelPrincess.name')}
                    </h1>
                    <ActionMenu
                        labelKey="rebelPrincess.progress.menu"
                        items={menuItems}
                        icons={PLAY_ACTION_ICON}
                        labels={PLAY_ACTION_LABEL}
                        onChoose={setConfirming}
                    />
                </div>
                <div className="flex flex-wrap items-center gap-2">
                    <Badge variant={PLAY_STATUS_BADGE[play.status].variant}>
                        {t(PLAY_STATUS_BADGE[play.status].label)}
                    </Badge>
                    <Badge variant="muted">
                        {fillPlaceholders(t('rebelPrincess.progress.roundCount'), {
                            count: String(play.rounds.length),
                        })}
                    </Badge>
                </div>
            </header>

            <PlayStandingsTable play={play} />

            <PlayRoundCards
                slug={slug}
                playId={playId}
                play={play}
                running={running}
                onDeleteRound={setDeleting}
            />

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

            <PlayActionBar
                slug={slug}
                playId={playId}
                running={running}
                finishOffered={finishOffered}
                onFinish={() => setConfirming('finish')}
            />
        </section>
    );
}
