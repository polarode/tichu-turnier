import { useRouterState } from '@tanstack/react-router';
import { LogIn } from 'lucide-react';
import { useEffect, useId, useRef, type FocusEvent } from 'react';

import { LoginForm } from '@/features/auth/components/login-form.component.tsx';
import { useSession } from '@/features/auth/hooks/auth-queries.hook.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { useHeaderPopover } from '@/shared/hooks/use-header-popover.hook.ts';

/**
 * Sign-in icon in the top-right corner, the avatar's counterpart while no account is signed
 * in. It opens the account form in place, so a visitor signs in without leaving the page; the
 * resulting session swaps it for the avatar. The Circle's own login does not pass through
 * here: that is the home page's short-name field.
 */
export function SignInPopover() {
    const { data: account, isError } = useSession();
    const pathname = useRouterState({ select: (state) => state.location.pathname });

    // The session is undefined while it loads: the corner stays empty then. It is null once it
    // is known to be absent, and a failed check leaves the icon as the only way in. Hiding
    // unmounts the popover, so it always comes back closed.
    const signedOut = account === null || (account === undefined && isError);
    if (!signedOut || pathname === '/login') return null;
    return <SignInPopoverEntry />;
}

function SignInPopoverEntry() {
    const { t } = useI18n();
    const { open, toggle, close, rootRef, triggerRef } = useHeaderPopover();
    const dialogRef = useRef<HTMLDivElement>(null);
    const titleId = useId();

    // Opening hands focus to the first field, so the visitor can type straight away.
    useEffect(() => {
        if (open) dialogRef.current?.querySelector('input')?.focus();
    }, [open]);

    // Tabbing out closes it; a click on bare page (null target) is left to the outside-click handling.
    const onRootBlur = (event: FocusEvent<HTMLDivElement>) => {
        const next = event.relatedTarget;
        if (next !== null && !event.currentTarget.contains(next)) close(false);
    };

    return (
        <div ref={rootRef} onBlur={onRootBlur} className="relative">
            <button
                ref={triggerRef}
                type="button"
                aria-label={t('auth.signIn')}
                aria-haspopup="dialog"
                aria-expanded={open}
                onClick={toggle}
                className="flex size-10 items-center justify-center rounded-md text-header-muted transition-colors outline-none hover:bg-header-active hover:text-header-foreground focus-visible:ring-2 focus-visible:ring-header-foreground"
            >
                <LogIn aria-hidden="true" className="size-5" />
            </button>

            {open && (
                <div
                    ref={dialogRef}
                    role="dialog"
                    aria-labelledby={titleId}
                    className="absolute right-0 z-10 mt-2 w-80 max-w-[calc(100vw-2rem)] rounded-md border border-border bg-popover p-4 text-popover-foreground shadow-lg"
                >
                    <h2 id={titleId} className="mb-3 text-base font-semibold">
                        {t('login.title')}
                    </h2>
                    {/* Stay on the page: the new session re-renders it, here as the avatar. */}
                    <LoginForm redirectTo={null} />
                </div>
            )}
        </div>
    );
}
