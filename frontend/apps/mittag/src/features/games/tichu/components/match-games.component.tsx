import type { TichuMatchGame } from '@/domain/tichu-match.domain.ts';
import { MatchGameCard } from '@/features/games/tichu/components/match-game-card.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The Match's Games, newest first, each as its compact card. */
export function MatchGames({ games }: { games: readonly TichuMatchGame[] }) {
    const { t } = useI18n();
    const newestFirst = [...games].sort((a, b) => b.number - a.number);

    return (
        <section className="flex flex-col gap-3">
            <h2 className="text-lg font-semibold">{t('tichu.match.games')}</h2>
            {newestFirst.length === 0 ? (
                <p className="text-sm text-muted-foreground">{t('tichu.match.noGames')}</p>
            ) : (
                <ul className="flex flex-col gap-1.5">
                    {newestFirst.map((game) => (
                        <li key={game.number}>
                            <MatchGameCard game={game} />
                        </li>
                    ))}
                </ul>
            )}
        </section>
    );
}
