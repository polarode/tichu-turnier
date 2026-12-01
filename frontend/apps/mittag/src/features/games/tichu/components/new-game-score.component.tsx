import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { toast } from '@tichu/ui/sonner.tsx';
import { useState } from 'react';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { TichuGameForm } from '@/features/games/tichu/components/tichu-game-form.component.tsx';
import { useRecordTichuGame } from '@/features/games/tichu/hooks/tichu-game-queries.hook.ts';
import {
    clearTichuDraft,
    lineUpFromDraft,
    readTichuDraft,
    tichuDraftKey,
} from '@/features/games/tichu/tichu-draft.ts';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Step 2 of a Tichu Game: the grid for the line-up in the Circle's draft, gated like the Circle
 * home. Without four seated Players in the draft it goes back to the line-up.
 */
export function NewGameScore({ slug }: { slug: string }) {
    return <CircleGate slug={slug}>{() => <ScoreStep slug={slug} />}</CircleGate>;
}

function ScoreStep({ slug }: { slug: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const players = usePlayersQuery(slug);
    const draftKey = tichuDraftKey(slug);
    const [draft] = useState(() => readTichuDraft(draftKey));
    const record = useRecordTichuGame(slug);

    if (players.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (players.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(players.error, t)}
            </p>
        );
    }

    const line = lineUpFromDraft(draft, players.data);
    if (line === null) return <Navigate to="/c/$slug/tichu/new" params={{ slug }} replace />;

    const onSave = async (input: TichuGameInput) => {
        await record.mutateAsync(input);
        clearTichuDraft(draftKey);
        toast(t('tichu.newGame.saved'));
        await navigate({ to: '/c/$slug', params: { slug } });
    };

    return (
        <TichuGameForm
            draftKey={draftKey}
            line={line}
            onSave={onSave}
            header={<h1 className="text-2xl font-semibold">{t('tichu.newGame.title')}</h1>}
            links={
                <Link
                    to="/c/$slug/tichu/new"
                    params={{ slug }}
                    className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
                >
                    {t('tichu.newGame.back')}
                </Link>
            }
        />
    );
}
