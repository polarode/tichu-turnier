import { buttonVariants } from '@tichu/ui/button.tsx';
import { Ban, MoreVertical, RotateCcw, Scale } from 'lucide-react';

import { MATCH_ACTION_LABEL, type MatchAction } from '@/features/games/tichu/match-action.ts';
import { MENU_ITEM_CLASS } from '@/shared/components/header-menu.component.tsx';
import { useHeaderPopover } from '@/shared/hooks/use-header-popover.hook.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The icon of each action in the menu. */
const ICONS = { abandon: Ban, draw: Scale, reopen: RotateCcw } as const;

/** The Match's small menu. Renders nothing without items; each item asks for a confirmation first. */
export function MatchMenu({
    items,
    onChoose,
}: {
    items: readonly MatchAction[];
    onChoose: (action: MatchAction) => void;
}) {
    const { t } = useI18n();
    const { open, toggle, close, rootRef, triggerRef } = useHeaderPopover();
    if (items.length === 0) return null;

    return (
        <div ref={rootRef} className="relative">
            <button
                ref={triggerRef}
                type="button"
                aria-label={t('tichu.match.menu')}
                aria-haspopup="menu"
                aria-expanded={open}
                onClick={toggle}
                className={buttonVariants({ variant: 'ghost', size: 'icon' })}
            >
                <MoreVertical aria-hidden="true" className="size-5" />
            </button>

            {open && (
                <div
                    role="menu"
                    aria-label={t('tichu.match.menu')}
                    className="absolute right-0 z-10 mt-1 min-w-48 overflow-hidden rounded-md border border-border bg-popover text-popover-foreground shadow-md"
                >
                    {items.map((action) => {
                        const Icon = ICONS[action];
                        return (
                            <button
                                key={action}
                                type="button"
                                role="menuitem"
                                className={MENU_ITEM_CLASS}
                                onClick={() => {
                                    close(false);
                                    onChoose(action);
                                }}
                            >
                                <Icon aria-hidden="true" className="size-4" />
                                {t(MATCH_ACTION_LABEL[action])}
                            </button>
                        );
                    })}
                </div>
            )}
        </div>
    );
}
