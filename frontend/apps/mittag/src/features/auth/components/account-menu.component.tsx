import { useNavigate } from '@tanstack/react-router';
import { LogOut } from 'lucide-react';

import { useLogout, useSession } from '@/features/auth/hooks/auth-queries.hook.ts';
import { isOwner } from '@/domain/account.domain.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { useHeaderPopover } from '@/shared/hooks/use-header-popover.hook.ts';

const MENU_ITEM_CLASS =
    'flex w-full items-center gap-2 px-3 py-2 text-sm transition-colors outline-none hover:bg-accent hover:text-accent-foreground focus-visible:bg-accent focus-visible:text-accent-foreground focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-inset disabled:opacity-50';

/**
 * Avatar in the header, shown only while an Owner is signed in. Its menu names the account
 * and offers log out, which returns to the home page's login form.
 */
export function AccountMenu() {
    const { t } = useI18n();
    const navigate = useNavigate();
    const logout = useLogout();
    const { data: account } = useSession();

    const { open, toggle, close, rootRef, triggerRef } = useHeaderPopover();

    if (!account || !isOwner(account)) return null;

    const onLogout = async () => {
        close(false);
        await logout.mutateAsync();
        await navigate({ to: '/' });
    };

    return (
        <div ref={rootRef} className="relative">
            <button
                ref={triggerRef}
                type="button"
                aria-label={t('auth.menu')}
                aria-haspopup="menu"
                aria-expanded={open}
                onClick={toggle}
                className="flex size-10 items-center justify-center rounded-full bg-primary text-primary-foreground transition-colors outline-none hover:bg-primary/90 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-header"
            >
                <span aria-hidden="true" className="text-sm font-semibold uppercase">
                    {account.email.charAt(0)}
                </span>
            </button>

            {open && (
                <div
                    role="menu"
                    aria-label={t('auth.menu')}
                    className="absolute right-0 z-10 mt-1 min-w-48 overflow-hidden rounded-md border border-border bg-popover text-popover-foreground shadow-md"
                >
                    <div className="border-b border-border px-3 py-2 text-sm">
                        <div className="text-xs text-muted-foreground">{t('auth.signedInAs')}</div>
                        <div className="truncate font-medium text-foreground">{account.email}</div>
                    </div>
                    <button
                        type="button"
                        role="menuitem"
                        onClick={onLogout}
                        disabled={logout.isPending}
                        className={MENU_ITEM_CLASS}
                    >
                        <LogOut aria-hidden="true" className="size-4" />
                        {logout.isPending ? t('auth.logout.pending') : t('auth.logout')}
                    </button>
                </div>
            )}
        </div>
    );
}
