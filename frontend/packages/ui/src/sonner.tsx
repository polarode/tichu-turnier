import {
    CircleCheckIcon,
    InfoIcon,
    LoaderCircleIcon,
    OctagonXIcon,
    TriangleAlertIcon,
} from 'lucide-react';
import type { CSSProperties } from 'react';
import { Toaster as Sonner, type ToasterProps } from 'sonner';

export { toast } from 'sonner';

/**
 * shadcn/ui Sonner (toast). Renders the toast stack; call `toast('…')` from
 * `@tichu/ui/sonner.tsx` anywhere in the app to show a message. Mount one
 * `<Toaster />` per app. The app passes the resolved theme (`light` or `dark`)
 * because this primitive does not read the theme itself. Toasts take the
 * popover tokens, so they follow the same light and dark palette as menus.
 * The shadcn template's `next-themes` dependency and its `animate-spin` loader
 * are dropped; the loader icon stays static.
 */
export function Toaster({
    theme = 'system',
    ...props
}: ToasterProps & { theme?: 'light' | 'dark' | 'system' }) {
    return (
        <Sonner
            data-slot="toaster"
            theme={theme}
            className="toaster group"
            icons={{
                success: <CircleCheckIcon className="size-4" />,
                info: <InfoIcon className="size-4" />,
                warning: <TriangleAlertIcon className="size-4" />,
                error: <OctagonXIcon className="size-4" />,
                loading: <LoaderCircleIcon className="size-4" />,
            }}
            style={
                {
                    '--normal-bg': 'var(--color-popover)',
                    '--normal-text': 'var(--color-popover-foreground)',
                    '--normal-border': 'var(--color-border)',
                    '--border-radius': '0.375rem',
                } as CSSProperties
            }
            {...props}
        />
    );
}
