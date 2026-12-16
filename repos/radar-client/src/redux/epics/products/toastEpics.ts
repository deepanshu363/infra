import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_REJECTED,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_REJECTED,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_REJECTED,
} from '../../slices/products';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(UPDATE_CAN_KEEP_PENDING, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_CAN_KEEP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_CAN_KEEP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
  mapActionsWithoutPayloads(UPDATE_VM_SIZE_PENDING, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_VM_SIZE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_VM_SIZE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
  mapActionsWithoutPayloads(UPDATE_ACTIVE_FLAG_PENDING, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_ACTIVE_FLAG_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),

  mapActionsWithDifferentPayloads(
    UPDATE_ACTIVE_FLAG_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
];
