import { Link } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';

import { canManageCircle } from '@/domain/circle.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { CircleStartTiles } from '@/features/circles/components/circle-start-tiles.component.tsx';
import { PinnedMatches } from '@/features/circles/components/pinned-matches.component.tsx';
import { RecentPlaysList } from '@/features/plays/components/recent-plays.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * A Circle's home. The Circle's own answer decides what the page shows: its home when the
 * caller has access (an Account or the Shared Login), its password form when it does not.
 * An unknown slug shows "Circle not found".
 *
 * Acting comes first: the start tiles name every Game Type, then come the Plays still running
 * and lastly the Circle's history.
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
                                className={buttonVariants({ variant: 'outline', size: 'touch' })}
                            >
                                {t('circles.settings.link')}
                            </Link>
                        ) : null}
                    </div>
                    <CircleStartTiles slug={view.slug} />
                    <PinnedMatches slug={view.slug} />
                    <RecentPlaysList slug={view.slug} />
                </section>
            )}
        </CircleGate>
    );
}
