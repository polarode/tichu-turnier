import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { toast } from '@tichu/ui/sonner.tsx';
import { useState } from 'react';

import type { Player } from '@/domain/player.domain.ts';
import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import type { TichuMatch } from '@/domain/tichu-match.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { TichuGameForm } from '@/features/games/tichu/components/tichu-game-form.component.tsx';
import {
    useRecordTichuMatchGame,
    useTichuMatchQuery,
} from '@/features/games/tichu/hooks/tichu-match-queries.hook.ts';
import { nextGameSeats } from '@/features/games/tichu/match-progress.ts';
import {
    clearTichuDraft,
    type LineUp,
    lineUpFromDraft,
    readTichuDraft,
    tichuMatchDraftKey,
    writeTichuSeats,
} from '@/features/games/tichu/tichu-draft.ts';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/**
 * The next Game of a running Match: its line-up from the Match draft (seeded from the Match's
 * current line-up when the draft has none) and the score grid. Gated like the Circle home.
 */
export function MatchGame({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>{() => <MatchGameStep slug={slug} playId={playId} />}</CircleGate>
    );
}

function MatchGameStep({ slug, playId }: { slug: string; playId: string }) {
    const { t } = useI18n();
    const players = usePlayersQuery(slug);
    const match = useTichuMatchQuery(slug, playId);

    if (players.isPending || match.isPending) {
        return <p className="text-muted-foreground">{t('common.loading')}</p>;
    }
    if (players.isError || match.isError) {
        const error = players.isError ? players.error : match.error;
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(error, t)}
            </p>
        );
    }
    if (match.data.status !== MatchStatus.RUNNING) {
        return <Navigate to="/c/$slug/tichu/match/$playId" params={{ slug, playId }} replace />;
    }
    return <MatchGameForm slug={slug} playId={playId} match={match.data} players={players.data} />;
}

function MatchGameForm({
    slug,
    playId,
    match,
    players,
}: {
    slug: string;
    playId: string;
    match: TichuMatch;
    players: readonly Player[];
}) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const draftKey = tichuMatchDraftKey(slug, playId);
    const record = useRecordTichuMatchGame(slug, playId);
    const [line] = useState(() => matchLineUp(draftKey, match, players));

    if (line === null) {
        return (
            <Navigate to="/c/$slug/tichu/match/$playId/line-up" params={{ slug, playId }} replace />
        );
    }

    const onSave = async (input: TichuGameInput) => {
        const answered = await record.mutateAsync(input);
        clearTichuDraft(draftKey);
        toast(t('tichu.match.gameSaved'));
        // A tie at or past the Target asks the table for a Draw or another Game on the progress screen.
        const tie = answered.status === MatchStatus.RUNNING && answered.tie;
        await navigate({
            to: '/c/$slug/tichu/match/$playId',
            params: { slug, playId },
            ...(tie ? { search: { tie: true } } : {}),
        });
    };

    return (
        <TichuGameForm
            draftKey={draftKey}
            line={line}
            onSave={onSave}
            header={
                <>
                    <h1 className="text-2xl font-semibold">
                        {fillPlaceholders(t('tichu.match.gameTitle'), {
                            n: String(match.games.length + 1),
                        })}
                    </h1>
                    <p className="text-muted-foreground">
                        {fillPlaceholders(t('tichu.match.targetLine'), {
                            target: String(match.target),
                        })}
                    </p>
                </>
            }
            links={
                <div className="flex flex-wrap gap-4">
                    <Link
                        to="/c/$slug/tichu/match/$playId"
                        params={{ slug, playId }}
                        className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
                    >
                        {t('tichu.match.backToMatch')}
                    </Link>
                    <Link
                        to="/c/$slug/tichu/match/$playId/line-up"
                        params={{ slug, playId }}
                        className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
                    >
                        {t('tichu.match.changeLineUp')}
                    </Link>
                </div>
            }
        />
    );
}

/**
 * The Game's line-up from the Match draft. Without a full line-up the draft is seeded from the
 * Match's current line-up, so the next Game starts with the same seats.
 */
function matchLineUp(
    draftKey: string,
    match: TichuMatch,
    players: readonly Player[],
): LineUp | null {
    const line = lineUpFromDraft(readTichuDraft(draftKey), players);
    if (line !== null) return line;
    writeTichuSeats(draftKey, nextGameSeats(match));
    return lineUpFromDraft(readTichuDraft(draftKey), players);
}
