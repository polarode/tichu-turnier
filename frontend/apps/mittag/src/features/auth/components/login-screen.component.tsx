import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { LoginForm } from '@/features/auth/components/login-form.component.tsx';

interface LoginScreenProps {
    /** The home page adds the table hint; the dedicated login page does not. */
    showHint: boolean;
    /** Where a successful sign-in goes; `null` stays on the current page. Defaults to the home page. */
    redirectTo?: '/' | null;
}

/** The sign-in screen: a heading, the form and, on the home page, the hint for players at the table. */
export function LoginScreen({ showHint, redirectTo }: LoginScreenProps) {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('login.title')}</h1>
            <LoginForm redirectTo={redirectTo} />
            {showHint ? <p className="text-sm text-muted-foreground">{t('login.hint')}</p> : null}
        </div>
    );
}
