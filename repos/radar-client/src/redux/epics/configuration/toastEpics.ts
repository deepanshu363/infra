import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_BUILD_CONFIGURATION_VALUE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('value', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('value', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_BUILD_CONFIGURATION_VALUE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('value', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('value', 'updating'),
  ),
  mapActionsWithoutPayloads(DELETE_BUILD_CONFIGURATION_VALUE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('value', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('value', 'deleting'),
  ),
  mapActionsWithoutPayloads(CREATE_BUILD_CONFIGURATION_GROUP, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('group', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('group', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_BUILD_CONFIGURATION_GROUP, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('group', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('group', 'updating'),
  ),
  mapActionsWithoutPayloads(DELETE_BUILD_CONFIGURATION_GROUP, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('group', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('group', 'deleting'),
  ),
  mapActionsWithoutPayloads(ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('value', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('value', 'updating'),
  ),
  mapActionsWithoutPayloads(REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('value', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('value', 'updating'),
  ),
];
