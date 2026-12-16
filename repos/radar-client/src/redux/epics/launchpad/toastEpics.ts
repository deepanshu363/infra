import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
} from '../../slices/launchpad';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_COMPONENT, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_COMPONENT_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('component', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_COMPONENT_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('component', 'creating'),
  ),
  mapActionsWithoutPayloads(CREATE_PRODUCT, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_PRODUCT_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_PRODUCT_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_VERSION, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_VERSION_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('version', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_VERSION_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('version', 'updating'),
  ),
  mapActionsWithoutPayloads(UPDATE_COMPONENT, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_COMPONENT_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('component', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_COMPONENT_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('component', 'updating'),
  ),
  mapActionsWithoutPayloads(UPDATE_PRODUCT, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_PRODUCT_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('product', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_PRODUCT_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('product', 'updating'),
  ),
];
