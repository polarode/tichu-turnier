import { useEffect, useState } from 'react';
import {
    clearDraft,
    type GameDraft,
    gameDraftSchema,
    readDraft,
    storeDraft,
} from '@tichu/rules/game-draft.ts';
import { type GameFormState, emptyFormState, teamPoints } from '@tichu/rules/game-form.model.ts';
import { GameGrid, type GridTeam } from '@tichu/rules/game-grid.tsx';
import type { GameFormValues } from '@tichu/rules/game-schemas.ts';
import { useGameForm } from '@tichu/rules/use-game-form.ts';
import { Button } from '@tichu/ui/button.tsx';
import { teamTone } from '@tichu/ui/team-tone.ts';

import {
    type GameWriteInput,
    isFrozen,
    type Matchup,
    type RecordedGame,
    seatOf,
    type TeamTable,
} from '@/domain/game.domain.ts';
import {
    fromRecordedGame,
    toWriteInput,
    victoryPoints,
} from '@/features/scoring/game-form.model.ts';
import { gameDraftKey } from '@/features/scoring/game-draft.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * `GAME_VALIDATION_INVALID` is field-anchored server-side
 * (`baseScore`/`position`/`call`/`bombs`/`players`/`teams`), but the grid has no
 * single input per anchor, so `applyServerError`'s default routes it to the
 * form-level `root` message. `GAME_CONFIRMED` and `GAME_CONCURRENT_MODIFICATION`
 * are handled explicitly in the submit handler — they change the form's mode
 * (read-only / reload) rather than annotate a field.
 */
interface GameEntryFormProps {
    table: TeamTable;
    /** The selected game's two playing teams, in seat order: slots 0–1 and 2–3. */
    matchup: Matchup;
    gameNumber: number;
    /**
     * Writes the game and resolves with the stored version: the team's create or
     * update, or an organizer's correction (ADR 0010). Rejections surface as ApiError.
     */
    save: (input: GameWriteInput) => Promise<RecordedGame>;
    /**
     * The stored game for this slot as the server last returned it (polled);
     * absent while nobody entered it. The form keeps the version it loaded, so a
     * newer one arriving mid-edit never overwrites unsaved input.
     */
    existingGame?: RecordedGame;
    /**
     * Reloads this game from the server and resolves with the stored version (if
     * any). Offered after a GAME_ALREADY_EXISTS collision and after a
     * GAME_CONCURRENT_MODIFICATION (the game changed underneath us).
     */
    onReload?: () => Promise<RecordedGame | undefined>;
    /** Invoked after the server accepted the write. */
    onSaved?: () => void;
    /** Invoked when a write is rejected because the table froze, so the table state can reload. */
    onFrozen?: () => void;
    /**
     * The tournament is no longer ACTIVE (S7c, #116): every write is rejected
     * server-side, so the form renders read-only from the start.
     */
    tournamentLocked?: boolean;
    /**
     * The game's matchup includes a withdrawn team (ADR 0011): the game is a Forfeit Game or
     * only viewed, so the form renders read-only and keeps no draft.
     */
    withdrawnMatchup?: boolean;
    /**
     * An organizer's correction of a completed table (ADR 0010). The table's freeze
     * does not apply: the correction is the one write a completed table accepts.
     */
    correcting?: boolean;
    /**
     * The games are loaded, so the stored version a draft started from can be checked. Until
     * then (or when they failed) the form opens on an empty fallback and must leave drafts alone.
     */
    draftsReady?: boolean;
}

/**
 * The game entry form for one game's [matchup]: turnier's wrapper around the shared
 * `GameGrid` (`@tichu/rules`). The wrapper owns saving, drafts, the read-only sources and
 * the server errors; the grid owns the entry itself. Victory Points are turnier's and render
 * in each team's points pill through `renderTeamExtra`.
 *
 * Read-only has three sources: the table being frozen (someone confirmed, ADR
 * 0006; the page explains who), the server rejecting a write with
 * `GAME_CONFIRMED` because the table froze mid-edit, or the tournament no longer
 * being ACTIVE (`tournamentLocked`, S7c). Error UX is per code (#101):
 * `GAME_VALIDATION_INVALID` → localized form message, `GAME_CONCURRENT_MODIFICATION`
 * → reload prompt, `GAME_CONFIRMED` → the form flips to read-only.
 *
 * The form edits the game version it [loaded] and saves against it. When a newer
 * version arrives (the games poll, #106), an untouched form takes it over quietly;
 * a form with unsaved input keeps it and offers the other team's version instead.
 */
export function GameEntryForm({
    table,
    matchup,
    gameNumber,
    save,
    existingGame,
    onReload,
    onSaved,
    onFrozen,
    tournamentLocked = false,
    withdrawnMatchup = false,
    correcting = false,
    draftsReady = false,
}: GameEntryFormProps) {
    const { t } = useI18n();

    // The stored version the form shows and saves against (null-version create when absent).
    const [loaded, setLoaded] = useState<RecordedGame | undefined>(existingGame);
    const valuesOf = (game: RecordedGame | undefined) =>
        game ? fromRecordedGame(game, matchup) : emptyFormState();

    // Drafts live only on the team score page: not in the correction dialog, and not for a
    // table or tournament that no longer accepts writes.
    const draftable =
        draftsReady &&
        !correcting &&
        !isFrozen(table.confirmation) &&
        !tournamentLocked &&
        !withdrawnMatchup;
    const draftKey = gameDraftKey(table, gameNumber);
    // Read once at mount; a draft restores only when it started from the version now stored.
    const [draft] = useState(() => {
        if (!draftable) return null;
        const stored = readDraft(draftKey, gameDraftSchema);
        return stored?.baseVersion === (existingGame?.version ?? null) ? stored : null;
    });
    const [restored, setRestored] = useState(draft !== null);

    const form = useGameForm(draft?.values ?? valuesOf(existingGame), t);

    const state: GameFormValues = form.watch();
    // Compared by value, not `formState.isDirty`: the grid writes through setValue,
    // which leaves react-hook-form's dirty tracking untouched.
    const serializedState = JSON.stringify(state);
    const dirty = serializedState !== JSON.stringify(valuesOf(loaded));
    // A stored version newer than the loaded one. Strictly newer: right after a save
    // the cached games still hold the older version until their refetch lands.
    const newer =
        existingGame && existingGame.version > (loaded?.version ?? 0) ? existingGame : undefined;

    function load(game: RecordedGame) {
        form.reset(fromRecordedGame(game, matchup));
        setLoaded(game);
        setRestored(false);
    }

    /**
     * Drops a restored draft: the form goes back to the stored game (the newer one when it
     * changed meanwhile, else the loaded one or empty) and the draft is gone.
     */
    function discardDraft() {
        if (newer) load(newer);
        else form.reset(valuesOf(loaded));
        setRestored(false);
        clearDraft(draftKey);
    }

    async function reload() {
        const latest = await onReload?.();
        if (latest) load(latest);
    }

    // A newer stored version arrived (the games poll): an untouched form takes it over.
    useEffect(() => {
        if (newer && !dirty) load(newer);
        // Only a version change re-decides; `dirty` alone must not reload mid-edit.
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [existingGame?.version]);

    // A frozen table is read-only on arrival; a GAME_CONFIRMED rejection latches
    // the same read-only mode when the table freezes mid-edit.
    const frozen = !correcting && isFrozen(table.confirmation);
    const confirmed = form.formState.errors.root?.type === 'confirmed';
    const readOnly = frozen || confirmed || tournamentLocked || withdrawnMatchup;

    // Save as you go: the draft mirrors the entry while it differs from the loaded game, and
    // is dropped once the entry matches it again (after a save or a load of the stored game).
    const loadedVersion = loaded?.version ?? null;
    useEffect(() => {
        if (!draftable || readOnly) return;
        if (dirty)
            storeDraft<GameDraft>(draftKey, {
                baseVersion: loadedVersion,
                values: form.getValues(),
            });
        else clearDraft(draftKey);
        // `serializedState` stands in for the values: the effect writes on each change, not each render.
    }, [draftable, readOnly, dirty, draftKey, serializedState, form, loadedVersion]);

    const submit = form.handleSubmit(async (values) => {
        const input = toWriteInput(values, matchup, gameNumber, loaded?.version ?? null);
        try {
            const recorded = await save(input);
            clearDraft(draftKey);
            // The saved game is the new baseline, so its own refetch is no change from elsewhere.
            load(recorded);
            onSaved?.();
        } catch (error) {
            if (error instanceof ApiError && error.code === 'GAME_CONFIRMED') {
                // The table froze mid-edit: latch read-only and reload the table
                // state so the page can say who confirmed.
                form.setError('root', { type: 'confirmed', message: t('error.gameConfirmed') });
                onFrozen?.();
                return;
            }
            if (error instanceof ApiError && error.code === 'GAME_CONCURRENT_MODIFICATION') {
                form.setError('root', {
                    type: 'concurrent',
                    message: t('scoring.concurrent.reloadPrompt'),
                });
                return;
            }
            if (error instanceof ApiError && error.code === 'GAME_ALREADY_EXISTS') {
                form.setError('root', { type: 'exists', message: t('error.gameAlreadyExists') });
                return;
            }
            applyServerError(form.setError, error, t);
        }
    });

    // Each team keeps its seat colour across games (A Jade, B Pagoda, C Star).
    const teams: readonly [GridTeam, GridTeam] = [
        {
            name: matchup[0].teamName,
            tone: teamTone(seatOf(table, matchup[0].teamId)),
            players: [matchup[0].players[0].name, matchup[0].players[1].name],
        },
        {
            name: matchup[1].teamName,
            tone: teamTone(seatOf(table, matchup[1].teamId)),
            players: [matchup[1].players[0].name, matchup[1].players[1].name],
        },
    ];

    /** The Victory Points each team gets once the result is complete; nothing while it is not. */
    function renderTeamExtra(team: 0 | 1, facts: GameFormState) {
        const points = teamPoints(facts, table);
        const vp = victoryPoints(facts, [points[0].total, points[1].total]);
        if (vp === null) return null;
        return (
            <>
                <span aria-hidden="true" className="text-muted-foreground">
                    {' · '}
                </span>
                <span aria-hidden="true">
                    <span className="font-semibold">{vp[team]}</span>{' '}
                    <span className="text-muted-foreground">{t('standings.victoryPoints')}</span>
                </span>
                <span className="sr-only">
                    {`${vp[team]} ${t('standings.victoryPoints.long')}`}
                </span>
            </>
        );
    }

    const rootError = form.formState.errors.root;
    const pending = form.formState.isSubmitting;

    return (
        <form
            onSubmit={submit}
            noValidate
            className="flex flex-col gap-4"
            aria-label={t('scoring.form.title')}
        >
            {restored && !readOnly ? (
                <div className="flex flex-col gap-2 rounded-md bg-muted px-3 py-2 text-sm sm:flex-row sm:items-center sm:justify-between">
                    <p role="status">{t('scoring.draft.restored')}</p>
                    <Button type="button" variant="outline" size="sm" onClick={discardDraft}>
                        {t('scoring.draft.discard')}
                    </Button>
                </div>
            ) : null}

            {newer && !readOnly ? (
                <div className="flex flex-col gap-2 rounded-md bg-muted px-3 py-2 text-sm sm:flex-row sm:items-center sm:justify-between">
                    {/* At a completed table the other writer can only be another organizer. */}
                    <p>
                        {t(correcting ? 'correction.changedElsewhere' : 'scoring.changedElsewhere')}
                    </p>
                    <Button type="button" variant="outline" size="sm" onClick={() => load(newer)}>
                        {t(
                            correcting
                                ? 'correction.changedElsewhere.load'
                                : 'scoring.changedElsewhere.load',
                        )}
                    </Button>
                </div>
            ) : null}

            <GameGrid
                form={form}
                readOnly={readOnly}
                bonuses={table}
                teams={teams}
                t={t}
                renderTeamExtra={renderTeamExtra}
                primaryAction={
                    <Button
                        type="submit"
                        size="touch"
                        disabled={readOnly || pending}
                        aria-busy={pending}
                    >
                        {pending
                            ? t('scoring.save.saving')
                            : loaded
                              ? t('scoring.save.update')
                              : t('scoring.save.create')}
                    </Button>
                }
            >
                {/* Once the page explains the freeze, the latched rejection needs no message of its own. */}
                <FormAlert
                    message={
                        rootError?.type === 'confirmed' && frozen ? undefined : rootError?.message
                    }
                />
                {rootError?.type === 'exists' && onReload ? (
                    <Button type="button" variant="outline" onClick={() => void reload()}>
                        {t('scoring.alreadyExists.load')}
                    </Button>
                ) : null}
                {rootError?.type === 'concurrent' && onReload ? (
                    <Button type="button" variant="outline" onClick={() => void reload()}>
                        {t('scoring.concurrent.reload')}
                    </Button>
                ) : null}
            </GameGrid>
        </form>
    );
}
