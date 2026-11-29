import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { TichuGameEntry } from '@/features/games/tichu/components/tichu-game-entry.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The New Game screen: the line-up and the grid of a Tichu Game in one Circle, gated like the Circle home. */
export function NewGame({ slug }: { slug: string }) {
    const { t } = useI18n();

    return (
        <CircleGate slug={slug}>
            {() => (
                <section className="flex flex-col gap-6">
                    <h1 className="text-2xl font-semibold">{t('tichu.newGame.title')}</h1>
                    <TichuGameEntry slug={slug} />
                </section>
            )}
        </CircleGate>
    );
}
