import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
} from '../../slices/configuration';

export const REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API: Api = {
  action: 'update',
  controller: 'buildconfiguration',
  method: 'removevaluefromgroup',
};

export const removeBuildConfigurationValueFromGroupEpic = ajaxPostEpicFactory(
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
