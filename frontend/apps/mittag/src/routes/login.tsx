import { createFileRoute } from '@tanstack/react-router';

import { LoginForm } from '@/features/auth/components/login-form.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The account form on its own page, for anyone who came here on purpose; the header's sign-in
 * icon opens the same form in place and stays out of this page's way.
 */
function LoginPage() {
    const { t } = useI18n();

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('login.title')}</h1>
            <LoginForm />
        </section>
    );
}

export const Route = createFileRoute('/login')({
    component: LoginPage,
});
