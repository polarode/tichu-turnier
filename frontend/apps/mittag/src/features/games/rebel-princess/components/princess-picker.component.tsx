import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@tichu/ui/dialog.tsx';
import { Check } from 'lucide-react';

import { princessLabelKey } from '@/features/games/rebel-princess/rebel-princess-names.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { PRINCESSES, type Princess } from '@/vocabulary/princess.enum.ts';

/**
 * The Princess of one seat, picked from the whole cast. On a phone a list beats a dropdown: every row
 * is a full touch target, the current one is marked, and "No Princess" comes first because a
 * participant may carry none.
 */
export function PrincessPicker({
    open,
    onOpenChange,
    title,
    current,
    onPick,
}: {
    open: boolean;
    onOpenChange: (open: boolean) => void;
    /** Already-localized heading that names the seat's occupant. */
    title: string;
    current: Princess | null;
    onPick: (princess: Princess | null) => void;
}) {
    const { t } = useI18n();

    return (
        <Dialog open={open} onOpenChange={onOpenChange}>
            <DialogContent closeLabel={t('common.close')}>
                <DialogHeader>
                    <DialogTitle>{title}</DialogTitle>
                </DialogHeader>
                <ul className="max-h-[60vh] overflow-y-auto">
                    {[null, ...PRINCESSES].map((princess) => {
                        const selected = princess === current;
                        return (
                            <li key={princess ?? 'none'}>
                                <button
                                    type="button"
                                    aria-pressed={selected}
                                    onClick={() => onPick(princess)}
                                    className="flex w-full items-center gap-2 rounded-md px-2 py-2.5 text-left text-sm outline-none hover:bg-accent hover:text-accent-foreground focus-visible:ring-2 focus-visible:ring-ring"
                                >
                                    <Check
                                        aria-hidden="true"
                                        className={
                                            selected
                                                ? 'size-4 text-primary'
                                                : 'size-4 text-transparent'
                                        }
                                    />
                                    {t(princessLabelKey(princess))}
                                </button>
                            </li>
                        );
                    })}
                </ul>
            </DialogContent>
        </Dialog>
    );
}
