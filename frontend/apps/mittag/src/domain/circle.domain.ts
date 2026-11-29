import { CircleAccess } from '@/vocabulary/circle-access.enum.ts';

/** A Circle as the Owner's list and the write responses show it. */
export interface Circle {
    id: string;
    slug: string;
    name: string;
}

/** A Circle with the access the signed-in caller has to it. */
export type CircleView = Circle & { access: CircleAccess };

/** Input for creating a Circle. The repository maps it to the wire payload. */
export interface NewCircle {
    name: string;
    slug: string;
    password: string;
}

/** Whether the caller may rename a Circle or set its Shared Login password. */
export function canManageCircle(view: CircleView | null | undefined): boolean {
    return view?.access === CircleAccess.OWNER || view?.access === CircleAccess.CIRCLE_ADMIN;
}
