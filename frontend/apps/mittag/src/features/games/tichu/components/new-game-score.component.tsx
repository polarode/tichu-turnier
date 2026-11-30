import { Link, Navigate, useNavigate } from '@tanstack/react-router';
import { GameGrid, type GridTeam } from '@tichu/rules/game-grid.tsx';
import { STANDARD_BONUSES } from '@tichu/rules/scoring-bonuses.ts';
import { useGameForm } from '@tichu/rules/use-game-form.ts';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { toast } from '@tichu/ui/sonner.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { teamTone } from '@tichu/ui/team-tone.ts';
import { useEffect, useState } from 'react';

import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { toTichuGameInput } from '@/features/games/tichu/game-form.model.ts';
import { useRecordTichuGame } from '@/features/games/tichu/hooks/tichu-game-queries.hook.ts';
import {
    clearTichuDraft,
    draftValuesOf,
    lineUpFromDraft,
    readTichuDraft,
    writeTichuValues,
} from '@/features/games/tichu/tichu-draft.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { applyServerError, localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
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
    const [draft] = useState(() => readTichuDraft(slug));
    const form = useGameForm(draftValuesOf(draft), t);
    const record = useRecordTichuGame(slug);
    // Every change is kept in the draft. Save clears the draft before it leaves, and a write
    // without a draft stores nothing, so a late change cannot bring the draft back.
    useEffect(() => {
        const subscription = form.watch(() => writeTichuValues(slug, form.getValues()));
        return () => subscription.unsubscribe();
    }, [form, slug]);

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

    const [a, b, c, d] = line;
    const teams: readonly [GridTeam, GridTeam] = [
        { name: teamNames(t, a.name, b.name), tone: teamTone(0), players: [a.name, b.name] },
        { name: teamNames(t, c.name, d.name), tone: teamTone(1), players: [c.name, d.name] },
    ];

    const submit = form.handleSubmit(async (values) => {
        try {
            await record.mutateAsync(toTichuGameInput(values, line));
        } catch (error) {
            applyServerError(form.setError, error, t, { fields: { position: 'positions' } });
            return;
        }
        clearTichuDraft(slug);
        toast(t('tichu.newGame.saved'));
        await navigate({ to: '/c/$slug', params: { slug } });
    });

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('tichu.newGame.title')}</h1>
            <p className="text-lg font-medium">
                {fillPlaceholders(t('tichu.play.teamsVersus'), {
                    team1: teams[0].name,
                    team2: teams[1].name,
                })}
            </p>
            <Link
                to="/c/$slug/tichu/new"
                params={{ slug }}
                className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
            >
                {t('tichu.newGame.back')}
            </Link>
            <form onSubmit={submit} noValidate className="flex flex-col gap-4">
                <GameGrid
                    form={form}
                    readOnly={false}
                    bonuses={STANDARD_BONUSES}
                    teams={teams}
                    t={t}
                    primaryAction={
                        <Button type="submit" size="touch">
                            {t('tichu.newGame.save')}
                        </Button>
                    }
                >
                    <FormAlert message={form.formState.errors.root?.message} />
                </GameGrid>
            </form>
        </section>
    );
}
