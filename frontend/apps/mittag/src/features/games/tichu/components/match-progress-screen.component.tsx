import { useQueryClient } from '@tanstack/react-query';
import { Link, useNavigate, useSearch } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { toast } from '@tichu/ui/sonner.tsx';
import { useState } from 'react';

import type { TichuMatch } from '@/domain/tichu-match.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { MatchGameLink } from '@/features/games/tichu/components/match-game-link.component.tsx';
import { MatchGames } from '@/features/games/tichu/components/match-games.component.tsx';
import { MatchSides, sideLabel } from '@/features/games/tichu/components/match-sides.component.tsx';
import {
    MatchTieBanner,
    MatchTieDialog,
} from '@/features/games/tichu/components/match-tie.component.tsx';
import {
    MATCH_ACTION_ICON,
    MATCH_ACTION_LABEL,
    type MatchAction,
} from '@/features/games/tichu/match-action.ts';
import { currentLineUp } from '@/features/games/tichu/match-progress.ts';
import { MATCH_STATUS_BADGE } from '@/features/games/tichu/match-status.ts';
import {
    useAbandonTichuMatch,
    useDrawTichuMatch,
    useReopenTichuMatch,
    useTichuMatchQuery,
} from '@/features/games/tichu/hooks/tichu-match-queries.hook.ts';
import { clearTichuDraft, tichuMatchDraftKey } from '@/features/games/tichu/tichu-draft.ts';
import { isNotFound } from '@/shared/api/api-error.ts';
import { ActionMenu, type ActionConfirmation } from '@/shared/components/action-menu.component.tsx';
import { ConfirmDialog } from '@/shared/components/confirm-dialog.component.tsx';
import { tichuMatchQueryKey } from '@/shared/constants/query-keys.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { CircleAccess } from '@/vocabulary/circle-access.enum.ts';
import { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/** What each action's confirmation says and what the toast reports; the button reads `MATCH_ACTION_LABEL`. */
const CONFIRMATION: Record<MatchAction, ActionConfirmation> = {
    abandon: {
        title: 'tichu.match.abandonTitle',
        description: 'tichu.match.abandonDescription',
        destructive: true,
        done: 'tichu.match.abandonedToast',
    },
    draw: {
        title: 'tichu.match.drawTitle',
        description: 'tichu.match.drawDescription',
        destructive: false,
        done: 'tichu.match.drawnToast',
    },
    reopen: {
        title: 'tichu.match.reopenTitle',
        description: 'tichu.match.reopenDescription',
        destructive: false,
        done: 'tichu.match.reopenedToast',
    },
};

/**
 * The confirmation's text: abandoning a Match with no Game discards it, which the dialog says; every
 * other action reads `CONFIRMATION`.
 */
function descriptionOf(action: MatchAction, match: TichuMatch): TranslationKey {
    if (action === 'abandon' && match.games.length === 0) {
        return 'tichu.match.abandonDiscardDescription';
    }
    return CONFIRMATION[action].description;
}

/** The progress screen of a Match: its status, both Sides, the Games and the Match's actions. Gated like the Circle home. */
export function MatchProgressScreen({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>
            {(view) => <MatchProgressStep slug={slug} playId={playId} access={view.access} />}
        </CircleGate>
    );
}

function MatchProgressStep({
    slug,
    playId,
    access,
}: {
    slug: string;
    playId: string;
    access: CircleAccess;
}) {
    const { t } = useI18n();
    const match = useTichuMatchQuery(slug, playId);

    if (match.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (match.isError) {
        if (isNotFound(match.error)) return <MatchNotFound slug={slug} />;
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(match.error, t)}
            </p>
        );
    }

    return <MatchView slug={slug} playId={playId} access={access} match={match.data} />;
}

function MatchView({
    slug,
    playId,
    access,
    match,
}: {
    slug: string;
    playId: string;
    access: CircleAccess;
    match: TichuMatch;
}) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const queryClient = useQueryClient();
    const search = useSearch({ strict: false });
    const running = match.status === MatchStatus.RUNNING;
    const tied = running && match.tie;
    // A tie that arrived with `?tie=true` asks the table once; dismissing removes the search again.
    const tieDialogOpen = tied && search.tie === true;
    const lineUp = currentLineUp(match);
    const [confirming, setConfirming] = useState<MatchAction | null>(null);
    const [failure, setFailure] = useState<unknown>(null);

    const abandon = useAbandonTichuMatch(slug, playId);
    const draw = useDrawTichuMatch(slug, playId);
    const reopen = useReopenTichuMatch(slug, playId);
    const mutations = { abandon, draw, reopen };

    const dismissTie = () =>
        navigate({
            to: '/c/$slug/tichu/match/$playId',
            params: { slug, playId },
            search: {},
            replace: true,
        });

    /** A Match with no Game was discarded by its abandon: Home opens, the Match and its draft are gone. */
    const discarded = () => {
        clearTichuDraft(tichuMatchDraftKey(slug, playId));
        toast(t('tichu.match.discardedToast'));
        void navigate({ to: '/c/$slug', params: { slug } });
    };

    /**
     * Runs one action; a failure is shown and the Match is fetched again, so the screen shows what stands.
     * Ending the Match (abandon or draw) drops the draft of its next Game, which can no longer be played.
     */
    const run = (action: MatchAction, onDone?: () => void) => {
        setFailure(null);
        mutations[action].mutate(undefined, {
            onSuccess: (result) => {
                if (result === null) {
                    discarded();
                    return;
                }
                if (action !== 'reopen') clearTichuDraft(tichuMatchDraftKey(slug, playId));
                toast(t(CONFIRMATION[action].done));
                onDone?.();
            },
            onError: (error) => {
                setFailure(error);
                void queryClient.invalidateQueries({ queryKey: tichuMatchQueryKey(slug, playId) });
            },
            onSettled: () => setConfirming(null),
        });
    };

    const menuItems: MatchAction[] = running
        ? tied
            ? ['abandon', 'draw']
            : ['abandon']
        : access === CircleAccess.OWNER
          ? ['reopen']
          : [];
    const status = MATCH_STATUS_BADGE[match.status];
    const winner = match.status === MatchStatus.WON ? match.winningSide : null;

    return (
        <section className="flex flex-col gap-6">
            <div className="flex items-start justify-between gap-3">
                <div className="flex flex-col items-start gap-2">
                    <h1 className="text-2xl font-semibold">
                        {fillPlaceholders(t('tichu.match.targetLine'), {
                            target: String(match.target),
                        })}
                    </h1>
                    <Badge variant={status.variant}>{t(status.label)}</Badge>
                </div>
                <ActionMenu
                    labelKey="tichu.match.menu"
                    items={menuItems}
                    icons={MATCH_ACTION_ICON}
                    labels={MATCH_ACTION_LABEL}
                    onChoose={setConfirming}
                />
            </div>
            {winner !== null ? (
                <p className="text-lg font-medium">
                    {fillPlaceholders(t('tichu.match.wonBy'), {
                        names: sideLabel(t, lineUp, winner),
                    })}
                </p>
            ) : null}
            {tied ? (
                <MatchTieBanner
                    slug={slug}
                    playId={playId}
                    total={match.totals[0]}
                    onDraw={() => setConfirming('draw')}
                />
            ) : null}
            <MatchSides match={match} />
            {running ? (
                <MatchGameLink
                    slug={slug}
                    playId={playId}
                    label={t('tichu.match.nextGame')}
                    className="flex h-14 items-center justify-center px-6 text-lg font-semibold"
                />
            ) : null}
            <MatchGames games={match.games} />
            {failure !== null && !tieDialogOpen ? (
                <p role="alert" className="text-sm text-destructive">
                    {localizedErrorMessage(failure, t)}
                </p>
            ) : null}
            {confirming !== null ? (
                <ConfirmDialog
                    titleKey={CONFIRMATION[confirming].title}
                    descriptionKey={descriptionOf(confirming, match)}
                    confirmLabelKey={MATCH_ACTION_LABEL[confirming]}
                    destructive={CONFIRMATION[confirming].destructive}
                    disabled={mutations[confirming].isPending}
                    onConfirm={() => run(confirming)}
                    onCancel={() => setConfirming(null)}
                />
            ) : null}
            {tieDialogOpen ? (
                <MatchTieDialog
                    slug={slug}
                    playId={playId}
                    total={match.totals[0]}
                    drawing={draw.isPending}
                    error={failure}
                    onDraw={() => run('draw', () => void dismissTie())}
                    onDismiss={() => void dismissTie()}
                />
            ) : null}
        </section>
    );
}

function MatchNotFound({ slug }: { slug: string }) {
    const { t } = useI18n();
    return (
        <div className="flex flex-col gap-4">
            <p className="text-destructive">{t('tichu.match.notFound')}</p>
            <Link
                to="/c/$slug"
                params={{ slug }}
                className="text-sm font-medium text-primary underline-offset-4 hover:underline"
            >
                {t('tichu.match.backToCircle')}
            </Link>
        </div>
    );
}
