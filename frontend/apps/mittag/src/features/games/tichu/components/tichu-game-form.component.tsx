import { GameGrid, type GridTeam } from '@tichu/rules/game-grid.tsx';
import { STANDARD_BONUSES } from '@tichu/rules/scoring-bonuses.ts';
import { useGameForm } from '@tichu/rules/use-game-form.ts';
import { Button } from '@tichu/ui/button.tsx';
import { teamTone } from '@tichu/ui/team-tone.ts';
import { type ReactNode, useEffect, useState } from 'react';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { toTichuGameInput } from '@/features/games/tichu/game-form.model.ts';
import {
    draftValuesOf,
    type LineUp,
    readTichuDraft,
    writeTichuValues,
} from '@/features/games/tichu/tichu-draft.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The score grid of one Tichu Game, shared by the Standalone Game and a Match's Game. The grid
 * values are kept under `draftKey` on every change, so a reload restores them. `onSave` gets the
 * scored input and throws on a refused save; the refusal lands at the grid or above Save.
 */
export function TichuGameForm({
    draftKey,
    line,
    onSave,
    header,
    links,
}: {
    draftKey: string;
    line: LineUp;
    onSave: (input: TichuGameInput) => Promise<void>;
    /** Shown above the teams line: the screen's heading. */
    header: ReactNode;
    /** Shown under the teams line: the screen's links. */
    links: ReactNode;
}) {
    const { t } = useI18n();
    const [draft] = useState(() => readTichuDraft(draftKey));
    const form = useGameForm(draftValuesOf(draft), t);
    // Every change is kept in the draft. Save clears the draft before it leaves, and a write
    // without a draft stores nothing, so a late change cannot bring the draft back.
    useEffect(() => {
        const subscription = form.watch(() => writeTichuValues(draftKey, form.getValues()));
        return () => subscription.unsubscribe();
    }, [draftKey, form]);

    const [a, b, c, d] = line;
    const teams: readonly [GridTeam, GridTeam] = [
        { name: teamNames(t, a.name, b.name), tone: teamTone(0), players: [a.name, b.name] },
        { name: teamNames(t, c.name, d.name), tone: teamTone(1), players: [c.name, d.name] },
    ];

    const submit = form.handleSubmit(async (values) => {
        try {
            await onSave(toTichuGameInput(values, line));
        } catch (error) {
            applyServerError(form.setError, error, t, { fields: { position: 'positions' } });
        }
    });

    return (
        <section className="flex flex-col gap-6">
            {header}
            <p className="text-lg font-medium">
                {fillPlaceholders(t('tichu.play.teamsVersus'), {
                    team1: teams[0].name,
                    team2: teams[1].name,
                })}
            </p>
            {links}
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
