import { Link } from '@tanstack/react-router';
import { Button, buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Play's next moves, pinned to the bottom of the page while the Rounds scroll under it: entering
 * the next Round as the primary action, with finishing the Play beside it once the Play has a Round
 * to end. Renders nothing once the Play is over, where there is nothing left to do.
 */
export function PlayActionBar({
    slug,
    playId,
    running,
    finishOffered,
    onFinish,
}: {
    slug: string;
    playId: string;
    running: boolean;
    /** The Play has a Round, so the table may end it. */
    finishOffered: boolean;
    onFinish: () => void;
}) {
    const { t } = useI18n();
    if (!running) return null;

    return (
        <div className="sticky bottom-0 z-10 -mx-4 flex gap-2 border-t border-border bg-background/95 px-4 py-3 backdrop-blur sm:-mx-6 sm:px-6">
            <Link
                to="/c/$slug/rebel-princess/$playId/round"
                params={{ slug, playId }}
                className={cn(buttonVariants({ size: 'touch' }), 'flex-1 font-semibold')}
            >
                {t('rebelPrincess.progress.nextRound')}
            </Link>
            {finishOffered ? (
                <Button type="button" variant="outline" size="touch" onClick={onFinish}>
                    {t('rebelPrincess.progress.finish')}
                </Button>
            ) : null}
        </div>
    );
}
