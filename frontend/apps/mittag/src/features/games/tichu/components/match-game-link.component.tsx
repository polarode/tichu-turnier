import { Link } from '@tanstack/react-router';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

/** The link to the score step of the Match's next Game, under the given label. */
export function MatchGameLink({
    slug,
    playId,
    label,
    className,
}: {
    slug: string;
    playId: string;
    label: string;
    className?: string;
}) {
    return (
        <Link
            to="/c/$slug/tichu/match/$playId/game"
            params={{ slug, playId }}
            className={cn(buttonVariants({ variant: 'default' }), className)}
        >
            {label}
        </Link>
    );
}
