import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { CircleEntryForm } from '@/features/circles/components/circle-entry-form.component.tsx';
import { LoginForm } from '@/features/auth/components/login-form.component.tsx';

interface LoginScreenProps {
    /** Where a successful sign-in goes; `null` stays on the current page. Defaults to the home page. */
    redirectTo?: '/' | null;
}

/**
 * The sign-in screen: the two ways in, one under the other. An Account signs in with email and
 * password; anyone at the table types the Circle's address and lands on its own login.
 */
export function LoginScreen({ redirectTo }: LoginScreenProps) {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('login.title')}</h1>
            <LoginForm redirectTo={redirectTo} />
            <div className="border-t border-border pt-6">
                <CircleEntryForm />
            </div>
        </div>
    );
}
