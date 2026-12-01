import { buttonVariants } from '@tichu/ui/button.tsx';
import { MoreVertical, type LucideIcon } from 'lucide-react';

import { MENU_ITEM_CLASS } from '@/shared/components/header-menu.component.tsx';
import { useHeaderPopover } from '@/shared/hooks/use-header-popover.hook.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * What one action's confirmation says and what its toast reports; the action's own label names the
 * menu item and the confirmation's button. Each game keeps one map of these per action.
 */
export interface ActionConfirmation {
    title: TranslationKey;
    description: TranslationKey;
    destructive: boolean;
    done: TranslationKey;
}

/**
 * The small menu of the actions a Play allows, such as finishing it or discarding it. Renders nothing
 * without items; each item asks for a confirmation first. The game that renders it owns the menu's
 * name, each action's icon and each action's label.
 */
export function ActionMenu<A extends string>({
    labelKey,
    items,
    icons,
    labels,
    onChoose,
}: {
    labelKey: TranslationKey;
    items: readonly A[];
    icons: Record<A, LucideIcon>;
    labels: Record<A, TranslationKey>;
    onChoose: (action: A) => void;
}) {
    const { t } = useI18n();
    const { open, toggle, close, rootRef, triggerRef } = useHeaderPopover();
    if (items.length === 0) return null;

    return (
        <div ref={rootRef} className="relative">
            <button
                ref={triggerRef}
                type="button"
                aria-label={t(labelKey)}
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
                    aria-label={t(labelKey)}
                    className="absolute right-0 z-10 mt-1 min-w-48 overflow-hidden rounded-md border border-border bg-popover text-popover-foreground shadow-md"
                >
                    {items.map((action) => {
                        const Icon: LucideIcon = icons[action];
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
                                {t(labels[action])}
                            </button>
                        );
                    })}
                </div>
            )}
        </div>
    );
}
