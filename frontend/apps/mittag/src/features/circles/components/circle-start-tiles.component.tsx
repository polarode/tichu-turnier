import { Link } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import type { ComponentType, ReactNode } from 'react';

import { REBEL_PRINCESS_GAME } from '@/features/games/rebel-princess/rebel-princess.descriptor.tsx';
import { TICHU_GAME } from '@/features/games/tichu/tichu.descriptor.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Circle home's start area: one tile per Game Type, each holding the actions that start it, so
 * every Game Type is reachable from the home (Tichu has two ways in, a single Game and a Match).
 */
export function CircleStartTiles({ slug }: { slug: string }) {
    const { t } = useI18n();

    return (
        <section className="flex flex-col gap-3">
            <h2 className="text-lg font-semibold">{t('circles.home.pickGame')}</h2>
            <div className="grid gap-3 sm:grid-cols-2">
                <StartTile
                    icon={TICHU_GAME.icon}
                    tone="text-primary"
                    name={t(TICHU_GAME.nameKey)}
                    subtitle={t('circles.home.tichuSubtitle')}
                >
                    <Link
                        to="/c/$slug/tichu/new"
                        params={{ slug }}
                        className={cn(buttonVariants({ size: 'touch' }), 'flex-1 font-semibold')}
                    >
                        {t('circles.home.newGame')}
                    </Link>
                    <Link
                        to="/c/$slug/tichu/match/new"
                        params={{ slug }}
                        className={cn(
                            buttonVariants({ variant: 'outline', size: 'touch' }),
                            'flex-1',
                        )}
                    >
                        {t('circles.home.newMatch')}
                    </Link>
                </StartTile>

                <StartTile
                    icon={REBEL_PRINCESS_GAME.icon}
                    tone="text-suit-star"
                    name={t(REBEL_PRINCESS_GAME.nameKey)}
                    subtitle={t('circles.home.rebelPrincessSubtitle')}
                >
                    <Link
                        to="/c/$slug/rebel-princess/new"
                        params={{ slug }}
                        className={cn(buttonVariants({ size: 'touch' }), 'flex-1 font-semibold')}
                    >
                        {t('circles.home.newPlay')}
                    </Link>
                </StartTile>
            </div>
        </section>
    );
}

/** One Game Type's tile: its icon and name, a line on what starting it means, then its actions. */
function StartTile({
    icon: Icon,
    tone,
    name,
    subtitle,
    children,
}: {
    icon: ComponentType<{ className?: string }>;
    tone: string;
    name: string;
    subtitle: string;
    children: ReactNode;
}) {
    return (
        <article className="flex flex-col gap-2 rounded-lg border border-border bg-card p-4">
            <div className="flex items-center gap-2">
                <Icon aria-hidden="true" className={cn('size-5', tone)} />
                <h3 className="font-semibold">{name}</h3>
            </div>
            <p className="text-sm text-muted-foreground">{subtitle}</p>
            <div className="mt-auto flex gap-2 pt-2">{children}</div>
        </article>
    );
}
