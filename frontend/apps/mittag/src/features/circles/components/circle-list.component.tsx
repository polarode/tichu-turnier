import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The Owner's home: the list of Circles. Empty until the Circle list arrives. */
export function CircleList() {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('circles.title')}</h1>
            <p className="text-sm text-muted-foreground">{t('circles.empty')}</p>
        </div>
    );
}
