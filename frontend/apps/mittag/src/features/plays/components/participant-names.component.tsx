import { cn } from '@tichu/ui/lib/utils.ts';
import type { ReactNode } from 'react';

import type { Participant } from '@/domain/play.domain.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** A participant's name: a Guest in italics (an `em`), a Player upright. */
export function ParticipantName({ participant }: { participant: Participant }) {
    return participant.kind === 'guest' ? (
        <em>{participant.name}</em>
    ) : (
        <span>{participant.name}</span>
    );
}

/** One name of a list, with whatever a game shows after it (a call badge, bombs). */
export interface NamedSeat {
    seat: number;
    participant: Participant;
    adornment?: ReactNode;
}

/** The names of a list in the order given, comma-separated, each followed by its adornment. */
export function ParticipantNames({ seats, className }: { seats: NamedSeat[]; className?: string }) {
    const { t } = useI18n();
    return (
        <span className={cn('min-w-0 break-words', className)}>
            {seats.map((seat, index) => (
                <span key={seat.seat}>
                    {index > 0 ? t('plays.nameSeparator') : null}
                    <ParticipantName participant={seat.participant} />
                    {seat.adornment}
                </span>
            ))}
        </span>
    );
}
