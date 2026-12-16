import { ok, oops } from '../../utilities/messages';
import { ToastMessage } from '../slices/toast/types';

export const createSuccessToastPayload =
  (item: string, action?: string, plural?: boolean) => (): ToastMessage => ({
    title: ok(item, action, plural),
  });

export const createErrorToastPayload =
  (item: string, action?: string) =>
  (subtitle: string): ToastMessage => ({
    title: oops(item, action),
    subtitle,
  });
