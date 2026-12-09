import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { ConfirmDialog } from '@/shared/components/confirm-dialog.component.tsx';
import { renderWithProviders } from '@/test-helpers/render-with-providers.tsx';

function renderDialog(overrides: { disabled?: boolean } = {}) {
    const onConfirm = vi.fn();
    const onCancel = vi.fn();
    renderWithProviders(
        <ConfirmDialog
            titleKey="tichu.newGame.title"
            descriptionKey="circles.login.intro"
            confirmLabelKey="players.sheet.clear"
            destructive={false}
            disabled={overrides.disabled ?? false}
            onConfirm={onConfirm}
            onCancel={onCancel}
        />,
        { initialLocale: 'en' },
    );
    return { onConfirm, onCancel };
}

describe('ConfirmDialog', () => {
    it('shows the title and the description', () => {
        renderDialog();

        expect(screen.getByRole('dialog', { name: 'New Game' })).toBeInTheDocument();
        expect(screen.getByText("Enter the Circle's password to continue.")).toBeInTheDocument();
    });

    it('calls onConfirm when the confirm button is pressed', async () => {
        const { onConfirm, onCancel } = renderDialog();

        await userEvent.click(screen.getByRole('button', { name: 'Clear seat' }));

        expect(onConfirm).toHaveBeenCalledTimes(1);
        expect(onCancel).not.toHaveBeenCalled();
    });

    it('calls onCancel when Cancel is pressed', async () => {
        const { onConfirm, onCancel } = renderDialog();

        await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));

        expect(onCancel).toHaveBeenCalledTimes(1);
        expect(onConfirm).not.toHaveBeenCalled();
    });

    it('calls onCancel when Escape is pressed', async () => {
        const { onCancel } = renderDialog();

        await userEvent.keyboard('{Escape}');

        expect(onCancel).toHaveBeenCalledTimes(1);
    });

    it('does not confirm while the confirm button is disabled', async () => {
        const { onConfirm } = renderDialog({ disabled: true });

        const confirm = screen.getByRole('button', { name: 'Clear seat' });
        expect(confirm).toBeDisabled();
        await userEvent.click(confirm);

        expect(onConfirm).not.toHaveBeenCalled();
    });
});
