import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  CREATE_JOB,
  CREATE_JOB_FULFILLED,
  CREATE_JOB_REJECTED,
  DELETE_JOB,
  DELETE_JOB_FULFILLED,
  DELETE_JOB_REJECTED,
  UPDATE_JOB,
  UPDATE_JOB_FULFILLED,
  UPDATE_JOB_REJECTED,
} from '../../slices/jobs';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_JOB, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_JOB_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('job', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_JOB_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('job', 'creating'),
  ),
  mapActionsWithoutPayloads(DELETE_JOB, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_JOB_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('job', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_JOB_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('job', 'deleting'),
  ),
  mapActionsWithoutPayloads(UPDATE_JOB, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_JOB_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('job', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_JOB_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('job', 'updating'),
  ),
];
