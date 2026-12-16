import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';

export const DELETE_BUILD_CONFIGURATION_GROUP_API: Api = {
  action: 'delete',
  controller: 'buildconfiguration',
  method: 'deletegroup',
};

export const deleteBuildConfigurationGroupEpic = ajaxPostEpicFactory(
  DELETE_BUILD_CONFIGURATION_GROUP_API,
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
