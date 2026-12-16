import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
} from '../../slices/docker';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(CREATE_DOCKER_IMAGE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    CREATE_DOCKER_IMAGE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('docker image', 'created'),
  ),
  mapActionsWithDifferentPayloads(
    CREATE_DOCKER_IMAGE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('docker image', 'creating'),
  ),
  mapActionsWithoutPayloads(UPDATE_DOCKER_IMAGE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_DOCKER_IMAGE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('docker image', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_DOCKER_IMAGE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('docker image', 'updating'),
  ),
  mapActionsWithoutPayloads(DELETE_DOCKER_IMAGE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DELETE_DOCKER_IMAGE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('docker image', 'deleted'),
  ),
  mapActionsWithDifferentPayloads(
    DELETE_DOCKER_IMAGE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('docker image', 'deleting'),
  ),
];
