import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
} from '../../slices/servers';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(DESTROY_SERVER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DESTROY_SERVER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('server', 'scheduled for destruction'),
  ),
  mapActionsWithDifferentPayloads(
    DESTROY_SERVER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('server', 'destroying'),
  ),
  mapActionsWithoutPayloads(DESTROY_SERVERS, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    DESTROY_SERVERS_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('servers', 'scheduled for destruction', true),
  ),
  mapActionsWithDifferentPayloads(
    DESTROY_SERVERS_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('servers', 'destroying'),
  ),
  mapActionsWithoutPayloads(PROVISION_SERVER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    PROVISION_SERVER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('server', 'scheduled for provisioning'),
  ),
  mapActionsWithDifferentPayloads(
    PROVISION_SERVER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('server', 'provisioning'),
  ),
  mapActionsWithoutPayloads(PROVISION_SERVERS, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    PROVISION_SERVERS_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('servers', 'scheduled for provisioning', true),
  ),
  mapActionsWithDifferentPayloads(
    PROVISION_SERVERS_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('servers', 'provisioning'),
  ),
  mapActionsWithoutPayloads(REBOOT_SERVER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    REBOOT_SERVER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('server', 'scheduled for reboot'),
  ),
  mapActionsWithDifferentPayloads(
    REBOOT_SERVER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('server', 'rebooting'),
  ),
  mapActionsWithoutPayloads(REBOOT_SERVERS, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    REBOOT_SERVERS_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('servers', 'scheduled for reboot', true),
  ),
  mapActionsWithDifferentPayloads(
    REBOOT_SERVERS_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('servers', 'rebooting'),
  ),
  mapActionsWithoutPayloads(RECONFIGURE_SERVER, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    RECONFIGURE_SERVER_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('server', 'scheduled for reconfiguration'),
  ),
  mapActionsWithDifferentPayloads(
    RECONFIGURE_SERVER_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('server', 'reconfiguring'),
  ),
  mapActionsWithoutPayloads(RECONFIGURE_SERVERS, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    RECONFIGURE_SERVERS_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('servers', 'scheduled for reconfiguration', true),
  ),
  mapActionsWithDifferentPayloads(
    RECONFIGURE_SERVERS_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('servers', 'reconfiguring'),
  ),
];
