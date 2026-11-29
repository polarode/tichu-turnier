import { useParams } from '@tanstack/react-router';
import { LogOut, Users } from 'lucide-react';

import { useCircle, useLeaveCircle } from '@/features/circles/hooks/circle-queries.hook.ts';
import { CircleAccess } from '@/vocabulary/circle-access.enum.ts';
import { MENU_ITEM_CLASS } from '@/shared/components/header-menu.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { useHeaderPopover } from '@/shared/hooks/use-header-popover.hook.ts';

/**
 * Header menu on a Circle's pages, offered only to a visitor who entered with the Circle's
 * Shared Login. Its one entry ends that Circle's session here and brings back the password form.
 */
export function CircleMenu() {
    const { slug } = useParams({ strict: false });
    if (!slug) return null;
    return <LeaveCircleMenu slug={slug} />;
}

function LeaveCircleMenu({ slug }: { slug: string }) {
    const { t } = useI18n();
    const circle = useCircle(slug);
    const leave = useLeaveCircle(slug);
    const { open, toggle, close, rootRef, triggerRef } = useHeaderPopover();

    if (circle.data?.access !== CircleAccess.SHARED_LOGIN) return null;

    const onLeave = async () => {
        close(false);
        await leave.mutateAsync();
    };

    return (
        <div ref={rootRef} className="relative">
            <button
                ref={triggerRef}
                type="button"
                aria-label={t('circles.menu')}
                aria-haspopup="menu"
                aria-expanded={open}
                onClick={toggle}
                className="flex size-10 items-center justify-center rounded-md text-header-muted transition-colors outline-none hover:bg-header-active hover:text-header-foreground focus-visible:ring-2 focus-visible:ring-header-foreground"
            >
                <Users aria-hidden="true" className="size-5" />
            </button>

            {open && (
                <div
                    role="menu"
                    aria-label={t('circles.menu')}
                    className="absolute right-0 z-10 mt-1 min-w-48 overflow-hidden rounded-md border border-border bg-popover text-popover-foreground shadow-md"
                >
                    <button
                        type="button"
                        role="menuitem"
                        onClick={onLeave}
                        disabled={leave.isPending}
                        className={MENU_ITEM_CLASS}
                    >
                        <LogOut aria-hidden="true" className="size-4" />
                        {t('circles.leave')}
                    </button>
                </div>
            )}
        </div>
    );
}
