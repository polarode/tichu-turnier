/**
 * Team tones: the colour identity of a team, as Tailwind classes and one raw colour for
 * inline styles. Tone 0 is the first team's colour (Jade), 1 the second (Pagoda), 2 the
 * third (Star). The app decides which tone a team gets: turnier gives each team the tone
 * of its seat at the table, so a team keeps its colour in every game it plays.
 * Literal class names so Tailwind picks them up; `tile` is a faint hint of the colour
 * for a team's box, and `fill` is the raw colour for inline styles such as the
 * base-score slider's split track.
 */
const TEAM_TONES = [
    {
        dot: 'bg-team-1',
        text: 'text-team-1',
        chip: 'bg-team-1-soft text-team-1',
        tile: 'border-team-1/40 bg-team-1-soft/50',
        fill: 'var(--color-team-1)',
    },
    {
        dot: 'bg-team-2',
        text: 'text-team-2',
        chip: 'bg-team-2-soft text-team-2',
        tile: 'border-team-2/40 bg-team-2-soft/50',
        fill: 'var(--color-team-2)',
    },
    {
        dot: 'bg-team-3',
        text: 'text-team-3',
        chip: 'bg-team-3-soft text-team-3',
        tile: 'border-team-3/40 bg-team-3-soft/50',
        fill: 'var(--color-team-3)',
    },
] as const;

export type TeamTone = (typeof TEAM_TONES)[number];

/** The tone at the 0-based [index]; a table has at most three teams. Falls back to the first tone. */
export function teamTone(index: number): TeamTone {
    return TEAM_TONES[index] ?? TEAM_TONES[0];
}
