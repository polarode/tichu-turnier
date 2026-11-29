import type { FieldValues, UseFormSetError } from 'react-hook-form';

import { ApiError } from '@/shared/api/api-error.ts';
import { errorMessageKey } from '@/shared/i18n/error-messages.ts';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';

/** Localizes a typed API failure (or any unexpected error) into a user-facing message. */
function localizedErrorMessage(error: unknown, t: I18n['t']): string {
    return error instanceof ApiError ? t(errorMessageKey(error.code)) : t('error.unknown');
}

/**
 * Routes a typed API failure into a react-hook-form as a form-level message under `root`.
 * Returns the localized message.
 */
export function applyServerError<TValues extends FieldValues>(
    setError: UseFormSetError<TValues>,
    error: unknown,
    t: I18n['t'],
): string {
    const message = localizedErrorMessage(error, t);
    setError('root', { type: 'server', message });
    return message;
}
