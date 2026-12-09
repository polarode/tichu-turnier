import { createFileRoute } from '@tanstack/react-router';

import { LoginScreen } from '@/features/auth/components/login-screen.component.tsx';

/** Both ways in on their own page; it stays available even while signed in. */
export const Route = createFileRoute('/login')({
    component: () => <LoginScreen />,
});
