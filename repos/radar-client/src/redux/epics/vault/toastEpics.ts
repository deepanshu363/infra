import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_CREDENTIAL, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_CREDENTIAL_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('credential', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_CREDENTIAL_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('credential', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_CREDENTIAL, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_CREDENTIAL_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('credential', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_CREDENTIAL_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('credential', 'updating'),
  ),
  mapActionsWithoutPayloads(DELETE_CREDENTIAL, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_CREDENTIAL_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('credential', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_CREDENTIAL_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('credential', 'deleting'),
  ),
];
