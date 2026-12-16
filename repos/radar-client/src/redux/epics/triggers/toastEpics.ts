import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_TRIGGER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_TRIGGER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('trigger', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_TRIGGER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('trigger', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_TRIGGER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_TRIGGER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('trigger', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_TRIGGER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('trigger', 'updating'),
  ),
  mapActionsWithoutPayloads(DELETE_TRIGGER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_TRIGGER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('trigger', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_TRIGGER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('trigger', 'deleting'),
  ),
];
