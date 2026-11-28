import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { GameGrid } from '../game-grid.tsx';
import type { GameFormValues } from '../game-schemas.ts';
import { emptyFormState } from '../game-form.model.ts';
import { rulesEn, type RulesKey } from '../catalogs/en.ts';
import { STANDARD_BONUSES } from '../scoring-bonuses.ts';
import { useGameForm } from '../use-game-form.ts';
import { teamTone } from '@tichu/ui/team-tone.ts';

const t = (key: RulesKey) => rulesEn[key];

const TEAMS = [
    { name: 'Alpha', tone: teamTone(0), players: ['Alice', 'Bob'] },
    { name: 'Beta', tone: teamTone(1), players: ['Carol', 'Dan'] },
] as const;

function Harness({ readOnly = false }: { readOnly?: boolean }) {
    const form = useGameForm(emptyFormState() as GameFormValues, t);
    return (
        <form onSubmit={form.handleSubmit(() => undefined)} noValidate>
            <GameGrid
                form={form}
                readOnly={readOnly}
                bonuses={STANDARD_BONUSES}
                teams={TEAMS}
                t={t}
                renderTeamExtra={(team) => <span>{`extra ${team}`}</span>}
                primaryAction={
                    <button type="submit" data-testid="submit">
                        Save game
                    </button>
                }
            >
                <p>child content</p>
            </GameGrid>
        </form>
    );
}

function teamGroup(name: string) {
    return screen.getByRole('group', { name });
}

describe('GameGrid', () => {
    it('updates the team points when finishing positions and a Tichu call change', async () => {
        const user = userEvent.setup();
        render(<Harness />);

        for (const player of ['Alice', 'Carol', 'Bob', 'Dan']) {
            await user.click(
                screen.getByRole('button', { name: `Set the next finishing position – ${player}` }),
            );
        }
        // Base 50 : 50, no bonus: the tie shows as 50 on both pills.
        expect(within(teamGroup('Alpha')).getByText('50')).toBeInTheDocument();
        expect(within(teamGroup('Beta')).getByText('50')).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: 'Tichu call – Alice: none' }));
        // Alice finished first and called a small Tichu: +100 on team Alpha.
        expect(within(teamGroup('Alpha')).getByText('150')).toBeInTheDocument();
        expect(within(teamGroup('Beta')).getByText('50')).toBeInTheDocument();
    });

    it('disables every control when read-only', () => {
        render(<Harness readOnly />);

        expect(
            screen.getByRole('button', { name: 'Set the next finishing position – Alice' }),
        ).toBeDisabled();
        expect(screen.getByRole('button', { name: 'Tichu call – Alice: none' })).toBeDisabled();
        expect(screen.getByRole('button', { name: 'Bombs – Alice: 0' })).toBeDisabled();
        expect(screen.getByRole('button', { name: '5 points more' })).toBeDisabled();
        expect(screen.getByRole('button', { name: 'Beschiss' })).toBeDisabled();
        expect(screen.getByRole('slider', { name: 'Base score' })).toBeDisabled();
    });

    it('renders the team extra, the children and the primary action', () => {
        render(<Harness />);

        expect(screen.getByText('extra 0')).toBeInTheDocument();
        expect(screen.getByText('extra 1')).toBeInTheDocument();
        expect(screen.getByText('child content')).toBeInTheDocument();
        expect(screen.getByTestId('submit')).toHaveTextContent('Save game');
    });

    it('shows the positions error when submitted with incomplete positions', async () => {
        const user = userEvent.setup();
        render(<Harness />);

        await user.click(screen.getByTestId('submit'));

        expect(await screen.findByRole('alert')).toHaveTextContent(
            rulesEn['tichu.validation.positions'],
        );
    });
});
