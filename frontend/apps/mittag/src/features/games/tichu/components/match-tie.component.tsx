import { Button } from '@tichu/ui/button.tsx';
import {
    Dialog,
    DialogContent,
    DialogFooter,
    DialogHeader,
    DialogTitle,
} from '@tichu/ui/dialog.tsx';

import { MatchGameLink } from '@/features/games/tichu/components/match-game-link.component.tsx';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The tie banner of a Running Match whose totals are equal at or past the Target: the choice
 * between a Draw (confirmed on the menu's dialog) and another Game.
 */
export function MatchTieBanner({
    slug,
    playId,
    total,
    onDraw,
}: {
    slug: string;
    playId: string;
    total: number;
    onDraw: () => void;
}) {
    const { t } = useI18n();
    return (
        <section
            role="status"
            className="flex flex-col gap-3 rounded-md border border-border bg-muted p-4"
        >
            <p className="font-medium">
                {fillPlaceholders(t('tichu.match.tieBanner'), { total: String(total) })}
            </p>
            <div className="flex flex-wrap gap-3">
                <Button type="button" variant="outline" onClick={onDraw}>
                    {t('tichu.match.draw')}
                </Button>
                <MatchGameLink slug={slug} playId={playId} label={t('tichu.match.anotherGame')} />
            </div>
        </section>
    );
}

/**
 * Asked on arrival at the progress screen after a Game that tied the Match (`?tie=true`): "Draw"
 * declares the draw at once, "Another Game" opens the next Game's score step. Closing it, with
 * Escape or the close button, reports `onDismiss`.
 */
export function MatchTieDialog({
    slug,
    playId,
    total,
    drawing,
    error,
    onDraw,
    onDismiss,
}: {
    slug: string;
    playId: string;
    total: number;
    drawing: boolean;
    error: unknown;
    onDraw: () => void;
    onDismiss: () => void;
}) {
    const { t } = useI18n();
    return (
        <Dialog open onOpenChange={(open) => (open ? undefined : onDismiss())}>
            <DialogContent aria-describedby={undefined}>
                <DialogHeader>
                    <DialogTitle>
                        {fillPlaceholders(t('tichu.match.tieTitle'), { total: String(total) })}
                    </DialogTitle>
                </DialogHeader>
                {error ? (
                    <p role="alert" className="text-sm text-destructive">
                        {localizedErrorMessage(error, t)}
                    </p>
                ) : null}
                <DialogFooter>
                    <Button type="button" variant="outline" disabled={drawing} onClick={onDraw}>
                        {t('tichu.match.draw')}
                    </Button>
                    <MatchGameLink
                        slug={slug}
                        playId={playId}
                        label={t('tichu.match.anotherGame')}
                    />
                </DialogFooter>
            </DialogContent>
        </Dialog>
    );
}
