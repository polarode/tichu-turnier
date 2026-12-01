import { Link, useNavigate } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { LineUpStep } from '@/features/games/tichu/components/line-up-step.component.tsx';
import { tichuMatchDraftKey } from '@/features/games/tichu/tichu-draft.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Changing the line-up of a Match's next Game: the seats of the Match draft, so a substitute can
 * take a seat. Done goes back to the Game, which is disabled until all four seats are filled.
 */
export function MatchLineUp({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>{() => <MatchLineUpStep slug={slug} playId={playId} />}</CircleGate>
    );
}

function MatchLineUpStep({ slug, playId }: { slug: string; playId: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('tichu.match.changeLineUp')}</h1>
            <Link
                to="/c/$slug/tichu/match/$playId/game"
                params={{ slug, playId }}
                className={cn(buttonVariants({ variant: 'link' }), 'w-fit')}
            >
                {t('tichu.match.backToGame')}
            </Link>
            <LineUpStep
                slug={slug}
                draftKey={tichuMatchDraftKey(slug, playId)}
                primary={{
                    label: t('tichu.match.done'),
                    onClick: () =>
                        navigate({
                            to: '/c/$slug/tichu/match/$playId/game',
                            params: { slug, playId },
                        }),
                }}
            />
        </section>
    );
}
