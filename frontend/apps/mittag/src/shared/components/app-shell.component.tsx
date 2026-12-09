import { Link } from '@tanstack/react-router';
import { Toaster } from '@tichu/ui/sonner.tsx';
import type { ReactNode } from 'react';

import { AccountMenu } from '@/features/auth/components/account-menu.component.tsx';
import { SignInPopover } from '@/features/auth/components/sign-in-popover.component.tsx';
import { CircleMenu } from '@/features/circles/components/circle-menu.component.tsx';
import { LanguageSwitcher } from '@/shared/i18n/language-switcher.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { ThemeSwitcher } from '@/shared/theme/theme-switcher.component.tsx';
import { useTheme } from '@/shared/theme/theme.context.tsx';

/** The persistent frame every screen renders into: title, theme and language switch. */
export function AppShell({ children }: { children: ReactNode }) {
    const { t } = useI18n();
    const { resolved } = useTheme();

    return (
        <div className="flex min-h-screen flex-col">
            <header className="border-b border-border bg-header text-header-foreground">
                <div className="mx-auto flex w-full max-w-5xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3 sm:px-6">
                    <Link
                        to="/"
                        className="rounded-md text-base font-semibold outline-none focus-visible:ring-2 focus-visible:ring-header-foreground"
                    >
                        {t('app.name')}
                    </Link>

                    <div className="ml-auto flex items-center gap-2 sm:gap-3">
                        <ThemeSwitcher />
                        <LanguageSwitcher />
                        <CircleMenu />
                        <SignInPopover />
                        <AccountMenu />
                    </div>
                </div>
            </header>

            <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-6 sm:px-6 sm:py-8">
                {children}
            </main>

            <Toaster theme={resolved} containerAriaLabel={t('common.notifications')} />
        </div>
    );
}
