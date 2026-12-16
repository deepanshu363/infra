import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';

export const DELETE_BUILD_CONFIGURATION_VALUE_API: Api = {
  action: 'delete',
  controller: 'buildconfiguration',
  method: 'deletevalue',
};

export const deleteBuildConfigurationValueEpic = ajaxPostEpicFactory(
  DELETE_BUILD_CONFIGURATION_VALUE_API,
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
