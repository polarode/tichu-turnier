import { cva, type VariantProps } from 'class-variance-authority';
import type { HTMLAttributes } from 'react';

import { cn } from './lib/utils.ts';

const badgeVariants = cva('inline-flex items-center rounded-full border font-medium', {
    variants: {
        variant: {
            default: 'border-transparent bg-primary text-primary-foreground',
            secondary: 'border-transparent bg-secondary text-secondary-foreground',
            outline: 'text-foreground',
            muted: 'border-transparent bg-muted text-muted-foreground',
            success: 'border-transparent bg-success-soft text-success',
            warning: 'border-transparent bg-warning-soft text-warning',
            destructive: 'border-transparent bg-destructive/10 text-destructive',
            team1: 'border-transparent bg-team-1-soft text-team-1',
            team2: 'border-transparent bg-team-2-soft text-team-2',
        },
        size: {
            default: 'px-2.5 py-0.5 text-xs',
            // A chip beside a line of text: a little smaller and tighter.
            sm: 'px-2 py-px text-[11px] leading-4',
        },
    },
    defaultVariants: {
        variant: 'default',
        size: 'default',
    },
});

export type BadgeProps = HTMLAttributes<HTMLSpanElement> & VariantProps<typeof badgeVariants>;

export function Badge({ className, variant, size, ...props }: BadgeProps) {
    return <span className={cn(badgeVariants({ variant, size }), className)} {...props} />;
}

export { badgeVariants };
