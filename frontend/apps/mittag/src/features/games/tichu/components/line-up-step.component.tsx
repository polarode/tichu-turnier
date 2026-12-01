import { Button } from '@tichu/ui/button.tsx';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';

import { LineUp } from '@/features/games/tichu/components/line-up.component.tsx';
import { isRematchOpen, isSameLineUp, rematchSeatsOf } from '@/features/games/tichu/rematch.ts';
import { TICHU_GAME } from '@/features/games/tichu/tichu.descriptor.tsx';
import {
    type DraftSeats,
    draftSeatsOf,
    lineUpFromDraft,
    readTichuDraft,
    seatsFromDraft,
    toDraftSeats,
    writeTichuSeats,
    type LineUp as FilledLineUp,
} from '@/features/games/tichu/tichu-draft.ts';
import { useLatestPlayQuery } from '@/features/plays/hooks/play-queries.hook.ts';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The button under the line-up: its label, extra gating beyond the full line-up, and what it does with the line-up. */
export interface LineUpPrimaryAction {
    label: string;
    /** Disables the action on top of the full line-up, for example an invalid Target. */
    disabled?: boolean;
    onClick: (line: FilledLineUp) => void;
}

/**
 * The line-up of a Tichu Game or Match: the seats kept in the draft under `draftKey` on every
 * change, so a reload restores them. `rematch` offers the latest Standalone Play's line-up while
 * it is recent. The primary action is enabled only once all four seats are filled.
 */
export function LineUpStep({
    slug,
    draftKey,
    rematch = false,
    primary,
}: {
    slug: string;
    draftKey: string;
    rematch?: boolean;
    primary: LineUpPrimaryAction;
}) {
    const { t } = useI18n();
    const players = usePlayersQuery(slug);
    // The clock is read once per visit, so the Rematch window is judged against the time the screen opened.
    const [openedAt] = useState(() => new Date());
    const [draftSeats, setDraftSeats] = useState<DraftSeats>(() =>
        draftSeatsOf(readTichuDraft(draftKey)),
    );

    // The seats need the Circle's names, so the line-up waits for its Player list.
    if (players.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (players.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(players.error, t)}
            </p>
        );
    }

    const line = lineUpFromDraft({ seats: draftSeats }, players.data);
    // Keeps the line-up in state and in the draft, so a reload restores it.
    const keepSeats = (seats: DraftSeats) => {
        setDraftSeats(seats);
        writeTichuSeats(draftKey, seats);
    };

    return (
        <>
            {rematch ? (
                <RematchOffer
                    slug={slug}
                    draftSeats={draftSeats}
                    openedAt={openedAt}
                    onRematch={keepSeats}
                />
            ) : null}
            <LineUp
                slug={slug}
                seats={seatsFromDraft(draftSeats, players.data)}
                onSeatsChange={(next) => keepSeats(toDraftSeats(next))}
            />
            <div className="flex justify-end">
                <Button
                    type="button"
                    size="touch"
                    disabled={line === null || primary.disabled === true}
                    onClick={() => {
                        if (line !== null) primary.onClick(line);
                    }}
                >
                    {primary.label}
                </Button>
            </div>
        </>
    );
}

/** The Rematch button: shows while the latest Tichu Play is recent and its line-up is not seated yet. */
function RematchOffer({
    slug,
    draftSeats,
    openedAt,
    onRematch,
}: {
    slug: string;
    draftSeats: DraftSeats;
    openedAt: Date;
    onRematch: (seats: DraftSeats) => void;
}) {
    const { t } = useI18n();
    const latestPlay = useLatestPlayQuery(slug, TICHU_GAME.type);
    const latest = latestPlay.data;
    const rematchSeats =
        latest && isRematchOpen(latest.lastActivityAt, openedAt) ? rematchSeatsOf(latest) : null;

    if (rematchSeats === null || isSameLineUp(draftSeats, rematchSeats)) return null;
    return (
        <div className="flex justify-start">
            <Button
                type="button"
                variant="outline"
                size="touch"
                onClick={() => onRematch(rematchSeats)}
            >
                <RotateCcw aria-hidden="true" />
                {t('tichu.newGame.rematch')}
            </Button>
        </div>
    );
}
