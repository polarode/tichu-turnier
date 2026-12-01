import type { ListedPlay } from '@/domain/play.domain.ts';
import { GAMES } from '@/features/games/games.ts';
import { GenericPlayCard } from '@/features/plays/components/generic-play-card.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * One Play as a card on the Circle home: its Game Type's own card, or the generic card for a Game
 * Type without one. The recent list and the pinned running Plays both pick their cards here.
 */
export function PlayCardFor({ play, slug }: { play: ListedPlay; slug: string }) {
    const { t } = useI18n();
    const game = GAMES.find((item) => item.type === play.gameType);
    if (!game) return <GenericPlayCard play={play} gameName={t('plays.otherGame')} />;
    return <game.PlayCard play={play} slug={slug} />;
}
