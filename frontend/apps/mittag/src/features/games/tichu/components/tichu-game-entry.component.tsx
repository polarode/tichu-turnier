import { emptyFormState } from '@tichu/rules/game-form.model.ts';
import { formatPoints, GameGrid, type GridTeam } from '@tichu/rules/game-grid.tsx';
import { useGameForm } from '@tichu/rules/use-game-form.ts';
import { STANDARD_BONUSES } from '@tichu/rules/scoring-bonuses.ts';
import { Button } from '@tichu/ui/button.tsx';
import { teamTone } from '@tichu/ui/team-tone.ts';
import { useEffect, useState } from 'react';

import type { Participant } from '@/domain/play.domain.ts';
import type { TichuGame, TichuGameTeam } from '@/domain/tichu-game.domain.ts';
import { LineUp, type Seats } from '@/features/games/tichu/components/line-up.component.tsx';
import { toTichuGameInput } from '@/features/games/tichu/game-form.model.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import { useRecordTichuGame } from '@/features/games/tichu/hooks/tichu-game-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * A Tichu Game being entered: the line-up owns the seats, and the grid and Save below it share
 * them. Save waits until all four seats are filled.
 */
export function TichuGameEntry({ slug }: { slug: string }) {
    const { t } = useI18n();
    const [seats, setSeats] = useState<Seats>([null, null, null, null]);
    const form = useGameForm(emptyFormState(), t);
    const [saved, setSaved] = useState<TichuGame | null>(null);
    const record = useRecordTichuGame(slug);
    // Any change to the grid starts the next entry, so the saved notice goes.
    useEffect(() => {
        const subscription = form.watch(() => setSaved(null));
        return () => subscription.unsubscribe();
    }, [form]);
    const line = fullLineUp(seats);
    const submit = form.handleSubmit(async (values) => {
        if (!line) return;
        try {
            const game = await record.mutateAsync(toTichuGameInput(values, line));
            // Reset before setSaved: the watch subscription above clears the notice on any form change.
            form.reset(emptyFormState());
            setSaved(game);
        } catch (error) {
            applyServerError(form.setError, error, t, { fields: { position: 'positions' } });
        }
    });

    const seatName = (seat: Participant | null) =>
        seat ? seat.name : t('tichu.newGame.gridEmptySeat');
    const teams: readonly [GridTeam, GridTeam] = [
        {
            name: teamName(t, 0, seats[0], seats[1]),
            tone: teamTone(0),
            players: [seatName(seats[0]), seatName(seats[1])],
        },
        {
            name: teamName(t, 1, seats[2], seats[3]),
            tone: teamTone(1),
            players: [seatName(seats[2]), seatName(seats[3])],
        },
    ];

    return (
        <>
            <LineUp
                slug={slug}
                seats={seats}
                onSeatsChange={(next) => {
                    setSeats(next);
                    setSaved(null);
                }}
            />
            <form onSubmit={submit} noValidate className="flex flex-col gap-4">
                {saved ? (
                    <p role="status" className="text-sm font-medium">
                        {savedNotice(t, saved)}
                    </p>
                ) : null}
                <GameGrid
                    form={form}
                    readOnly={false}
                    bonuses={STANDARD_BONUSES}
                    teams={teams}
                    t={t}
                    primaryAction={
                        <Button type="submit" size="touch" disabled={!line}>
                            {t('tichu.newGame.save')}
                        </Button>
                    }
                >
                    <FormAlert message={form.formState.errors.root?.message} />
                </GameGrid>
            </form>
        </>
    );
}

/** The four seated Participants in seat order, or null while a seat is empty. */
function fullLineUp(seats: Seats): [Participant, Participant, Participant, Participant] | null {
    const [a, b, c, d] = seats;
    return a && b && c && d ? [a, b, c, d] : null;
}

/** A team's name: its two seated Players joined, or "Team n" while one of its seats is empty. */
function teamName(
    t: I18n['t'],
    team: number,
    first: Participant | null,
    second: Participant | null,
): string {
    return first && second
        ? teamNames(t, first.name, second.name)
        : fillPlaceholders(t('tichu.newGame.team'), { n: String(team + 1) });
}

/** A saved Game as the notice reads it, from the response: both team names and their scores. */
function savedNotice(t: I18n['t'], game: TichuGame): string {
    const [team1, team2] = game.teams;
    return fillPlaceholders(t('tichu.newGame.saved'), {
        team1: namesOf(t, team1),
        score1: formatPoints(team1.score),
        team2: namesOf(t, team2),
        score2: formatPoints(team2.score),
    });
}

function namesOf(t: I18n['t'], team: TichuGameTeam): string {
    const [first, second] = team.seats;
    return teamNames(t, first.participant.name, second.participant.name);
}
