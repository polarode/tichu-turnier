import { createFileRoute } from '@tanstack/react-router';

import { LoginScreen } from '@/features/auth/components/login-screen.component.tsx';

/** The login form on its own; it stays available even while signed in. */
export const Route = createFileRoute('/login')({
    component: () => <LoginScreen showHint={false} />,
});
