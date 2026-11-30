import { Link } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { useId } from 'react';

import { canManageCircle } from '@/domain/circle.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { PinnedMatches } from '@/features/circles/components/pinned-matches.component.tsx';
import { RecentPlaysList } from '@/features/plays/components/recent-plays.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * A Circle's home. The Circle's own answer decides what the page shows: its home when the
 * caller has access (an Account or the Shared Login), its password form when it does not.
 * An unknown slug shows "Circle not found".
 */
export function CircleHome({ slug }: { slug: string }) {
    const { t } = useI18n();

    return (
        <CircleGate slug={slug}>
            {(view) => (
                <section className="flex flex-col gap-6">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                        <h1 className="text-2xl font-semibold">{view.name}</h1>
                        {canManageCircle(view) ? (
                            <Link
                                to="/c/$slug/settings"
                                params={{ slug: view.slug }}
                                className="inline-flex h-11 items-center rounded-md border border-input bg-card px-4 text-sm font-medium outline-none hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring"
                            >
                                {t('circles.settings.link')}
                            </Link>
                        ) : null}
                    </div>
                    <PinnedMatches />
                    <div className="flex flex-col gap-3 sm:flex-row">
                        <Link
                            to="/c/$slug/tichu/new"
                            params={{ slug: view.slug }}
                            className="inline-flex h-14 flex-1 items-center justify-center rounded-md bg-primary px-6 text-lg font-semibold text-primary-foreground outline-none hover:bg-primary/90 focus-visible:ring-2 focus-visible:ring-ring"
                        >
                            {t('circles.home.newGame')}
                        </Link>
                        <ComingSoonNewMatch />
                    </div>
                    <RecentPlaysList slug={view.slug} />
                </section>
            )}
        </CircleGate>
    );
}

/** The disabled New Match button; its caption is linked to it for screen readers. */
function ComingSoonNewMatch() {
    const { t } = useI18n();
    const captionId = useId();
    return (
        <div className="flex flex-1 flex-col gap-1">
            <Button
                type="button"
                size="touch"
                disabled
                aria-describedby={captionId}
                className="h-14 text-lg font-semibold"
            >
                {t('circles.home.newMatch')}
            </Button>
            <p id={captionId} className="text-center text-sm text-muted-foreground">
                {t('circles.home.comingSoon')}
            </p>
        </div>
    );
}
