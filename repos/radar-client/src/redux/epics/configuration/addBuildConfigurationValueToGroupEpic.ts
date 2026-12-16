import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
} from '../../slices/configuration';

export const ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API: Api = {
  action: 'update',
  controller: 'buildconfiguration',
  method: 'addvaluetogroup',
};

export const addBuildConfigurationValueToGroupEpic = ajaxPostEpicFactory(
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
