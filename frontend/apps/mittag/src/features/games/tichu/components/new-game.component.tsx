import { useNavigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';

import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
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
} from '@/features/games/tichu/tichu-draft.ts';
import { useLatestPlayQuery } from '@/features/plays/hooks/play-queries.hook.ts';
import { usePlayersQuery } from '@/features/players/hooks/player-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Step 1 of a Tichu Game: the line-up, gated like the Circle home. The seats are kept in the
 * Circle's draft on every change, so a reload restores them and step 2 reads them.
 */
export function NewGame({ slug }: { slug: string }) {
    const { t } = useI18n();

    return (
        <CircleGate slug={slug}>
            {() => (
                <section className="flex flex-col gap-6">
                    <h1 className="text-2xl font-semibold">{t('tichu.newGame.title')}</h1>
                    <LineUpStep slug={slug} />
                </section>
            )}
        </CircleGate>
    );
}

function LineUpStep({ slug }: { slug: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const players = usePlayersQuery(slug);
    const latestPlay = useLatestPlayQuery(slug, TICHU_GAME.type);
    const [openedAt] = useState(() => new Date());
    const [draftSeats, setDraftSeats] = useState<DraftSeats>(() =>
        draftSeatsOf(readTichuDraft(slug)),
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
    // Keeps the line-up in state and in the Circle's draft, so a reload restores it.
    const keepSeats = (seats: DraftSeats) => {
        setDraftSeats(seats);
        writeTichuSeats(slug, seats);
    };
    // The Rematch shows while the latest Tichu Play is recent and its line-up is not seated yet.
    // The clock is read once per visit, so the window is judged against the time the screen opened.
    const latest = latestPlay.data;
    const rematchSeats =
        latest && isRematchOpen(latest.startedAt, openedAt) ? rematchSeatsOf(latest) : null;

    return (
        <>
            {rematchSeats !== null && !isSameLineUp(draftSeats, rematchSeats) && (
                <div className="flex justify-start">
                    <Button
                        type="button"
                        variant="outline"
                        size="touch"
                        onClick={() => keepSeats(rematchSeats)}
                    >
                        <RotateCcw aria-hidden="true" />
                        {t('tichu.newGame.rematch')}
                    </Button>
                </div>
            )}
            <LineUp
                slug={slug}
                seats={seatsFromDraft(draftSeats, players.data)}
                onSeatsChange={(next) => keepSeats(toDraftSeats(next))}
            />
            <div className="flex justify-end">
                <Button
                    type="button"
                    size="touch"
                    disabled={line === null}
                    onClick={() => navigate({ to: '/c/$slug/tichu/new/score', params: { slug } })}
                >
                    {t('tichu.newGame.continue')}
                </Button>
            </div>
        </>
    );
}
