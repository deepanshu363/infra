import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
} from '../../slices/product';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(TOGGLE_FAVORITE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    TOGGLE_FAVORITE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    TOGGLE_FAVORITE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
  mapActionsWithDifferentPayloads(
    DISABLE_PRODUCT_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    DISABLE_PRODUCT_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
];
