import { useNavigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { useId, useState } from 'react';

import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { LineUpStep } from '@/features/games/tichu/components/line-up-step.component.tsx';
import { nextGameSeats } from '@/features/games/tichu/match-progress.ts';
import {
    isValidTarget,
    parseCustomTarget,
    TARGET_MAX,
    TARGET_MIN,
    TARGET_STEP,
} from '@/features/games/tichu/match-target.ts';
import { useCreateTichuMatch } from '@/features/games/tichu/hooks/tichu-match-queries.hook.ts';
import {
    clearTichuDraft,
    type LineUp,
    tichuMatchDraftKey,
    tichuNewMatchDraftKey,
    writeTichuSeats,
} from '@/features/games/tichu/tichu-draft.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

const PRESET_TARGETS = [500, 1000] as const;
type TargetChoice = (typeof PRESET_TARGETS)[number] | 'custom';

/** The New Match screen: the Target above the line-up of Game 1, gated like the Circle home. */
export function NewMatch({ slug }: { slug: string }) {
    return <CircleGate slug={slug}>{() => <NewMatchStep slug={slug} />}</CircleGate>;
}

function NewMatchStep({ slug }: { slug: string }) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const create = useCreateTichuMatch(slug);
    const [choice, setChoice] = useState<TargetChoice>(PRESET_TARGETS[0]);
    const [customText, setCustomText] = useState('');
    const customId = useId();
    const targetLabelId = useId();

    const customTarget = parseCustomTarget(customText);
    const customInvalid =
        choice === 'custom' && (customTarget === null || !isValidTarget(customTarget));
    const target = choice === 'custom' ? (customInvalid ? null : customTarget) : choice;

    const start = async (line: LineUp) => {
        if (target === null) return;
        try {
            const match = await create.mutateAsync({ target, seats: line });
            clearTichuDraft(tichuNewMatchDraftKey(slug));
            writeTichuSeats(tichuMatchDraftKey(slug, match.playId), nextGameSeats(match));
            await navigate({
                to: '/c/$slug/tichu/match/$playId/game',
                params: { slug, playId: match.playId },
            });
        } catch {
            // The failure is shown above Start, from the mutation's error.
        }
    };

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('tichu.match.newTitle')}</h1>
            <div className="flex flex-col gap-3">
                <p id={targetLabelId} className="text-sm font-medium">
                    {t('tichu.match.target')}
                </p>
                <div role="group" aria-labelledby={targetLabelId} className="flex flex-wrap gap-2">
                    {PRESET_TARGETS.map((preset) => (
                        <TargetButton
                            key={preset}
                            pressed={choice === preset}
                            onClick={() => setChoice(preset)}
                        >
                            {String(preset)}
                        </TargetButton>
                    ))}
                    <TargetButton pressed={choice === 'custom'} onClick={() => setChoice('custom')}>
                        {t('tichu.match.customTarget')}
                    </TargetButton>
                </div>
                {choice === 'custom' ? (
                    <div className="max-w-xs">
                        <FormField
                            id={customId}
                            label={t('tichu.match.customTargetInput')}
                            type="number"
                            inputMode="numeric"
                            min={TARGET_MIN}
                            max={TARGET_MAX}
                            step={TARGET_STEP}
                            value={customText}
                            onChange={(event) => setCustomText(event.target.value)}
                            error={customInvalid ? t('tichu.match.targetError') : undefined}
                        />
                    </div>
                ) : null}
            </div>
            <FormAlert
                message={create.isError ? localizedErrorMessage(create.error, t) : undefined}
            />
            <LineUpStep
                slug={slug}
                draftKey={tichuNewMatchDraftKey(slug)}
                rematch
                primary={{
                    label: t('tichu.match.start'),
                    disabled: target === null,
                    onClick: start,
                }}
            />
        </section>
    );
}

function TargetButton({
    pressed,
    onClick,
    children,
}: {
    pressed: boolean;
    onClick: () => void;
    children: string;
}) {
    return (
        <Button
            type="button"
            size="touch"
            variant={pressed ? 'default' : 'outline'}
            aria-pressed={pressed}
            onClick={onClick}
        >
            {children}
        </Button>
    );
}
