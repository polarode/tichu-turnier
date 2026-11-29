import type { CSSProperties, ReactNode } from 'react';
import type { UseFormReturn } from 'react-hook-form';
import { CircleHelp, Minus, Plus, X } from 'lucide-react';
import { Button } from '@tichu/ui/button.tsx';
import { Popover, PopoverContent, PopoverTrigger } from '@tichu/ui/popover.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import type { TeamTone } from '@tichu/ui/team-tone.ts';

import type { RulesKey } from './catalogs/en.ts';
import {
    type BonusSource,
    doubleWinTeam,
    gameWinner,
    type GameFormState,
    nextFinishPosition,
    PLAYER_SLOTS,
    type PlayerSlot,
    teamOfSlot,
    teamPoints,
    type TeamPoints,
    type TichuCall,
    withSlot,
} from './game-form.model.ts';
import { fillPlaceholders } from './fill-placeholders.ts';
import type { GameFormValues } from './game-schemas.ts';
import type { ScoringBonuses } from './scoring-bonuses.ts';

/** Card points per team range from −25 to 125 in steps of 5. */
const BASE_SCORE_MIN = -25;
const BASE_SCORE_MAX = 125;
const BASE_SCORE_STEP = 5;

/**
 * Where each team's name and points sit in the scoreboard's phone grid (four columns):
 * each name spans half the first row, including its half above the centred label;
 * the points take the outer columns of the second row, around the label.
 */
const PHONE_SCOREBOARD = [
    { name: 'col-start-1 col-end-3 justify-self-start', points: 'col-start-1 justify-self-start' },
    { name: 'col-start-3 col-end-5 justify-self-end', points: 'col-start-4 justify-self-end' },
] as const;

/** A points figure with a typographic minus when negative: `50`, `−25`. */
export function formatPoints(points: number): string {
    return points < 0 ? `−${Math.abs(points)}` : `${points}`;
}

/** A signed points figure for the pill and the breakdown: `+100`, `−200`, and `+0` for zero. */
function formatSigned(points: number): string {
    return points < 0 ? formatPoints(points) : `+${points}`;
}

/**
 * One team as the grid shows it: a display name, its colour and its two players. The grid
 * maps `players[0]` and `players[1]` onto the team's two slots in order: team 0 holds slots
 * 0 and 1, team 1 holds slots 2 and 3, so `players[0]` is the first of the team's rows.
 */
export interface GridTeam {
    name: string;
    tone: TeamTone;
    players: readonly [string, string];
}

export interface GameGridProps {
    /** The form from `useGameForm`; the grid reads its live state and writes through it. */
    form: UseFormReturn<GameFormValues>;
    /** Disables every control: a frozen table, a locked tournament, a withdrawn matchup. */
    readOnly: boolean;
    /** The table's bonus values, feeding the team points. */
    bonuses: ScoringBonuses;
    /** The two playing teams, in slot order. */
    teams: readonly [GridTeam, GridTeam];
    t: (key: RulesKey) => string;
    /**
     * Rendered inside a team's points pill after the total. The legend narrows to make room
     * whenever it returns something for either team.
     */
    renderTeamExtra?: (team: 0 | 1, facts: GameFormState, points: TeamPoints) => ReactNode;
    /** Rendered between the slider block and the bottom row. */
    children?: ReactNode;
    /** Rendered in the bottom row next to Beschiss, e.g. the submit button. */
    primaryAction?: ReactNode;
}

/**
 * The v1-style game entry grid (S5c, #101) for one game: a per-player finish-cycling button,
 * tri-state Tichu toggle, bomb counter, one base-score slider for team 0 with the complement
 * derived, and a Beschiss toggle. Each team keeps its colour. Controlled by the form it is
 * given: it watches the form for its live state and writes the facts through it. The client
 * math is display-only; the server returns the authoritative outcome (ADR 0004).
 */
export function GameGrid({
    form,
    readOnly,
    bonuses,
    teams,
    t,
    renderTeamExtra,
    children,
    primaryAction,
}: GameGridProps) {
    const state: GameFormValues = form.watch();
    const dw = doubleWinTeam(state.positions);
    const points = teamPoints(state, bonuses);
    const totals: [number, number] = [points[0].total, points[1].total];
    const winner = gameWinner(state, totals);
    // Computed once per render so the legend width and the pills agree.
    const extras = ([0, 1] as const).map(
        (team) => renderTeamExtra?.(team, state, points[team]) ?? null,
    );
    // Each legend narrows whenever either team shows extra content (both or neither in practice).
    const wideLegend = extras.some((extra) => extra !== null);
    const positionsError = form.formState.errors.positions?.message;

    function nameOf(slot: PlayerSlot): string {
        return teams[teamOfSlot(slot)].players[slot % 2 === 0 ? 0 : 1];
    }

    /** One line of the bonus breakdown, e.g. "Tichu Alice: succeeded" or "Double win". */
    function describeBonus(source: BonusSource): string {
        if (source.kind === 'DOUBLE_WIN') return t('tichu.bonus.doubleWin');
        const label = fillPlaceholders(
            t(source.kind === 'SMALL_TICHU' ? 'tichu.bonus.smallTichu' : 'tichu.bonus.grandTichu'),
            { name: nameOf(source.slot) },
        );
        return `${label}: ${t(source.success ? 'tichu.bonus.succeeded' : 'tichu.bonus.failed')}`;
    }

    function bonusLabel(team: 0 | 1): string {
        return fillPlaceholders(t('tichu.bonus.explain'), { team: teams[team].name });
    }

    /**
     * A team's signed bonus sum plus a (?) button that opens the breakdown of each source,
     * in the team's [tone] slightly faded; nothing without bonus sources.
     */
    function bonusSuffix(team: 0 | 1, tone: string) {
        if (points[team].bonuses.length === 0) return null;
        return (
            <>
                <span className={cn(tone, 'opacity-80')}>
                    {` ${formatSigned(points[team].bonus)}`}
                </span>
                <Popover>
                    <PopoverTrigger
                        aria-label={bonusLabel(team)}
                        className={cn(
                            "relative -my-1 ml-0.5 inline-flex size-6 items-center justify-center rounded-full align-middle focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none after:absolute after:-inset-2.5 after:content-['']",
                            tone,
                            'opacity-80 hover:opacity-100',
                        )}
                    >
                        <CircleHelp aria-hidden="true" className="size-3.5" />
                    </PopoverTrigger>
                    <PopoverContent
                        aria-label={bonusLabel(team)}
                        align="end"
                        className="w-auto max-w-64 p-3 text-sm"
                    >
                        <ul className="flex flex-col gap-1">
                            {points[team].bonuses.map((source, index) => (
                                <li key={index} className="flex justify-between gap-4">
                                    <span>{describeBonus(source)}</span>
                                    <span className="font-semibold tabular-nums">
                                        {formatSigned(source.points)}
                                    </span>
                                </li>
                            ))}
                        </ul>
                    </PopoverContent>
                </Popover>
            </>
        );
    }

    function assignFinish(slot: PlayerSlot) {
        const pos = nextFinishPosition(state.positions);
        if (pos === null) return;
        form.setValue('positions', withSlot(state.positions, slot, pos), { shouldValidate: true });
    }

    function resetFinish(slot: PlayerSlot) {
        form.setValue('positions', withSlot(state.positions, slot, null), { shouldValidate: true });
    }

    function cycleCall(slot: PlayerSlot) {
        const order: TichuCall[] = ['NONE', 'SMALL', 'GRAND'];
        const current = order.indexOf(state.calls[slot]);
        const nextCall = order[(current + 1) % order.length] ?? 'NONE';
        form.setValue('calls', withSlot(state.calls, slot, nextCall));
    }

    // The slider is moot on a double win (base fixed at 0 : 0) and in read-only mode.
    const baseScoreLocked = readOnly || dw !== null;
    // On a double win the thumb sits in the middle of the range and the track splits
    // evenly. Display only: the entered value stays in the form for when the win is undone.
    const sliderValue = dw === null ? state.baseScoreTeam0 : (BASE_SCORE_MIN + BASE_SCORE_MAX) / 2;

    function stepBaseScore(delta: number) {
        const next = Math.min(
            BASE_SCORE_MAX,
            Math.max(BASE_SCORE_MIN, state.baseScoreTeam0 + delta),
        );
        form.setValue('baseScoreTeam0', next);
    }

    function cycleBombs(slot: PlayerSlot) {
        form.setValue('bombs', withSlot(state.bombs, slot, (state.bombs[slot] + 1) % 4));
    }

    const callLabel: Record<TichuCall, string> = {
        NONE: t('tichu.call.none'),
        SMALL: t('tichu.call.small'),
        GRAND: t('tichu.call.grand'),
    };

    return (
        <>
            {/* One group per team, its box tinted with a hint of the team colour. Phones stack each player's name above three equal
                44px controls; from `sm` up name and controls share one row. The team's
                total points sit in a pill on the box's top border, opposite its name; the
                scoreboard by the slider breaks them down into card and bonus points. Team
                extras (the caller's `renderTeamExtra`, e.g. victory points) end the pill. */}
            {([0, 1] as const).map((team) => (
                <fieldset
                    key={team}
                    className={cn(
                        'relative flex flex-col gap-3 rounded-md border p-3',
                        teams[team].tone.tile,
                    )}
                >
                    <legend
                        className={cn(
                            // Leaves room for the pill opposite on the border; wider with the extra content.
                            wideLegend ? 'max-w-[calc(100%-13rem)]' : 'max-w-[calc(100%-10rem)]',
                            'truncate rounded-full px-2.5 py-0.5 text-sm font-semibold',
                            teams[team].tone.chip,
                        )}
                    >
                        {teams[team].name}
                    </legend>
                    {/* The padding box starts below the 24px legend: -top-6 lines the
                        pill up with it, and py-px plus the border keeps the same height. */}
                    <p className="absolute -top-6 right-3 rounded-full border border-border bg-card px-2.5 py-px text-sm font-semibold">
                        {winner === team ? (
                            <>
                                <span aria-hidden="true">🏆 </span>
                                <span className="sr-only">{`${t('tichu.winner')}: `}</span>
                            </>
                        ) : null}
                        {formatPoints(points[team].total)}
                        {extras[team]}
                    </p>
                    {PLAYER_SLOTS.filter((slot) => teamOfSlot(slot) === team).map((slot) => {
                        const name = nameOf(slot);
                        const position = state.positions[slot];
                        const bombs = state.bombs[slot];
                        return (
                            <div
                                key={slot}
                                className="grid gap-2 sm:grid-cols-[minmax(0,1fr)_repeat(3,6.5rem)] sm:items-center"
                            >
                                <span className="truncate text-sm font-medium">{name}</span>
                                <div className="grid grid-cols-3 gap-2 sm:contents">
                                    {position === null ? (
                                        <Button
                                            type="button"
                                            size="touch"
                                            variant="outline"
                                            className="px-2"
                                            disabled={readOnly}
                                            aria-label={`${t('tichu.finish.assign')} – ${name}`}
                                            onClick={() => assignFinish(slot)}
                                        >
                                            {t('tichu.finish.label')}
                                        </Button>
                                    ) : (
                                        <Button
                                            type="button"
                                            size="touch"
                                            variant="secondary"
                                            className="px-2"
                                            disabled={readOnly}
                                            aria-label={`${t('tichu.finish.reset')} – ${name}: ${position}.`}
                                            onClick={() => resetFinish(slot)}
                                        >
                                            <span className="font-semibold">{position}.</span>
                                            <X
                                                aria-hidden="true"
                                                className="size-4 text-muted-foreground"
                                            />
                                        </Button>
                                    )}
                                    <Button
                                        type="button"
                                        size="touch"
                                        variant={
                                            state.calls[slot] === 'NONE' ? 'outline' : 'secondary'
                                        }
                                        className={cn(
                                            'px-2',
                                            state.calls[slot] === 'NONE' && 'text-muted-foreground',
                                        )}
                                        disabled={readOnly}
                                        aria-label={`${t('tichu.call.label')} – ${name}: ${callLabel[state.calls[slot]]}`}
                                        onClick={() => cycleCall(slot)}
                                    >
                                        {state.calls[slot] === 'NONE'
                                            ? t('tichu.call.prompt')
                                            : callLabel[state.calls[slot]]}
                                    </Button>
                                    <Button
                                        type="button"
                                        size="touch"
                                        variant={bombs === 0 ? 'outline' : 'secondary'}
                                        className="px-2"
                                        disabled={readOnly}
                                        aria-label={`${t('tichu.bombs.label')} – ${name}: ${bombs}`}
                                        onClick={() => cycleBombs(slot)}
                                    >
                                        <span
                                            aria-hidden="true"
                                            className={bombs === 0 ? 'opacity-50' : undefined}
                                        >
                                            💣
                                        </span>
                                        <span>{bombs}</span>
                                    </Button>
                                </div>
                            </div>
                        );
                    })}
                </fieldset>
            ))}

            {positionsError ? (
                <p role="alert" className="text-sm text-destructive">
                    {positionsError}
                </p>
            ) : null}

            <div className="flex flex-col gap-1">
                {/* A scoreboard right above the slider: each team's card points in its seat
                    colour on the side of the track that is theirs, the label centred between
                    them. On phones the team names get a row of their own above the points, each
                    across half the width, so they are not squeezed beside the numbers; from sm:
                    up everything sits in one row. With bonus sources the points carry their
                    signed sum and a (?) button that opens the breakdown of each source. The
                    slider's aria-valuetext announces the card-point split, so the names and card
                    points are hidden from assistive tech; the bonus parts are not. */}
                <div className="grid grid-cols-[minmax(0,1fr)_auto_auto_minmax(0,1fr)] items-center gap-x-3 gap-y-1 sm:grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)] sm:gap-3">
                    {([0, 1] as const).map((team) => (
                        // On phones the wrapper is display: contents, so each part carries aria-hidden itself.
                        <div
                            key={team}
                            className={cn(
                                'contents sm:flex sm:min-w-0 sm:items-center sm:gap-2',
                                team === 1 && 'sm:order-last sm:flex-row-reverse',
                            )}
                        >
                            <span
                                aria-hidden="true"
                                className={cn(
                                    'min-w-0 max-w-full truncate rounded-full px-2.5 py-0.5 text-sm font-semibold',
                                    'row-start-1',
                                    PHONE_SCOREBOARD[team].name,
                                    teams[team].tone.chip,
                                )}
                            >
                                {teams[team].name}
                            </span>
                            <span
                                className={cn(
                                    'shrink-0 whitespace-nowrap',
                                    'row-start-2',
                                    PHONE_SCOREBOARD[team].points,
                                )}
                            >
                                <span
                                    aria-hidden="true"
                                    className={cn(
                                        'text-2xl font-bold tabular-nums',
                                        teams[team].tone.text,
                                    )}
                                >
                                    {formatPoints(points[team].base)}
                                </span>
                                <span className="text-lg font-semibold">
                                    {bonusSuffix(team, teams[team].tone.text)}
                                </span>
                            </span>
                        </div>
                    ))}
                    <label
                        htmlFor="base-score"
                        className="col-start-2 col-end-4 row-start-2 justify-self-center text-xs font-medium tracking-wide text-muted-foreground uppercase sm:col-auto sm:row-auto"
                    >
                        {t('tichu.baseScore.label')}
                    </label>
                </div>
                {/* ±5 steppers: dragging a 30-step slider precisely is fiddly on a phone. */}
                <div className="flex items-center gap-2">
                    <Button
                        type="button"
                        size="touch"
                        variant="outline"
                        className="w-11 px-0"
                        disabled={baseScoreLocked || state.baseScoreTeam0 <= BASE_SCORE_MIN}
                        aria-label={t('tichu.baseScore.decrease')}
                        onClick={() => stepBaseScore(-BASE_SCORE_STEP)}
                    >
                        <Minus aria-hidden="true" className="size-4" />
                    </Button>
                    <input
                        id="base-score"
                        type="range"
                        min={BASE_SCORE_MIN}
                        max={BASE_SCORE_MAX}
                        step={BASE_SCORE_STEP}
                        value={sliderValue}
                        disabled={baseScoreLocked}
                        aria-valuetext={fillPlaceholders(t('tichu.baseScore.valueText'), {
                            team0: teams[0].name,
                            points0: formatPoints(points[0].base),
                            team1: teams[1].name,
                            points1: formatPoints(points[1].base),
                        })}
                        className="score-split h-11 min-w-0 flex-1"
                        style={
                            {
                                '--split': `${((sliderValue - BASE_SCORE_MIN) / (BASE_SCORE_MAX - BASE_SCORE_MIN)) * 100}%`,
                                '--split-left': teams[0].tone.fill,
                                '--split-right': teams[1].tone.fill,
                            } as CSSProperties
                        }
                        onChange={(e) => form.setValue('baseScoreTeam0', Number(e.target.value))}
                    />
                    <Button
                        type="button"
                        size="touch"
                        variant="outline"
                        className="w-11 px-0"
                        disabled={baseScoreLocked || state.baseScoreTeam0 >= BASE_SCORE_MAX}
                        aria-label={t('tichu.baseScore.increase')}
                        onClick={() => stepBaseScore(BASE_SCORE_STEP)}
                    >
                        <Plus aria-hidden="true" className="size-4" />
                    </Button>
                </div>
            </div>

            {children}

            {/* Phones: one row, the primary save taking the wider right-hand cell under the thumb. */}
            <div className="grid grid-cols-[auto_minmax(0,1fr)] gap-2 sm:flex sm:items-center sm:justify-between">
                <Button
                    type="button"
                    size="touch"
                    variant={state.beschiss ? 'destructive' : 'outline'}
                    disabled={readOnly}
                    aria-pressed={state.beschiss}
                    onClick={() => form.setValue('beschiss', !state.beschiss)}
                >
                    {state.beschiss ? `${t('tichu.beschiss.label')} ✓` : t('tichu.beschiss.label')}
                </Button>
                {primaryAction}
            </div>
        </>
    );
}
