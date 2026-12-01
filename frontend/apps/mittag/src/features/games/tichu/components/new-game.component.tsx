import { useNavigate } from '@tanstack/react-router';

import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { LineUpStep } from '@/features/games/tichu/components/line-up-step.component.tsx';
import { tichuDraftKey } from '@/features/games/tichu/tichu-draft.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Step 1 of a Tichu Game: the line-up, gated like the Circle home. The seats are kept in the
 * Circle's draft on every change, so a reload restores them and step 2 reads them.
 */
export function NewGame({ slug }: { slug: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();

    return (
        <CircleGate slug={slug}>
            {() => (
                <section className="flex flex-col gap-6">
                    <h1 className="text-2xl font-semibold">{t('tichu.newGame.title')}</h1>
                    <LineUpStep
                        slug={slug}
                        draftKey={tichuDraftKey(slug)}
                        rematch
                        primary={{
                            label: t('tichu.newGame.continue'),
                            onClick: () =>
                                navigate({ to: '/c/$slug/tichu/new/score', params: { slug } }),
                        }}
                    />
                </section>
            )}
        </CircleGate>
    );
}
