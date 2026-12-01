import { useRunningPlaysQuery } from '@/features/plays/hooks/play-queries.hook.ts';
import { PlayCardFor } from '@/features/plays/components/play-card-for.component.tsx';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Circle's running Plays (its running Matches) at the top of its home, as their cards, most
 * recently active first. Nothing shows while none runs or while the first load is pending; a failed
 * first load shows a small alert. A background refresh that fails keeps the last list.
 */
export function PinnedMatches({ slug }: { slug: string }) {
    const { t } = useI18n();
    const running = useRunningPlaysQuery(slug);

    if (running.data === undefined) {
        if (running.isError) {
            return (
                <div role="alert">
                    <p className="text-sm text-destructive">
                        {localizedErrorMessage(running.error, t)}
                    </p>
                </div>
            );
        }
        return null;
    }
    if (running.data.length === 0) return null;

    return (
        <section className="flex flex-col gap-2">
            <h2 className="sr-only">{t('plays.running')}</h2>
            <ul className="flex flex-col gap-1.5">
                {running.data.map((play) => (
                    <li key={play.playId}>
                        <PlayCardFor play={play} slug={slug} />
                    </li>
                ))}
            </ul>
        </section>
    );
}
