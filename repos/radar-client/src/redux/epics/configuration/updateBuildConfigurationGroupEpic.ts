import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';

export const UPDATE_BUILD_CONFIGURATION_GROUP_API: Api = {
  action: 'update',
  controller: 'buildconfiguration',
  method: 'updategroup',
};

export const updateBuildConfigurationGroupEpic = ajaxPostEpicFactory(
  UPDATE_BUILD_CONFIGURATION_GROUP_API,
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CANCEL,
  (_, state) => state.buildConfiguration.group,
);
