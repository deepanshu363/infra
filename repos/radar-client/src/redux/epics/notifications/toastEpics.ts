import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
} from '../../slices/notifications';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(UPDATE_NOTIFICATION, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_NOTIFICATION_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('notification', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_NOTIFICATION_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('notification', 'updating'),
  ),
];
