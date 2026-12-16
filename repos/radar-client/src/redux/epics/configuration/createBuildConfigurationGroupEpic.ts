import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';
import { createGroup } from '../../slices/configuration/helpers';

export const CREATE_BUILD_CONFIGURATION_GROUP_API: Api = {
  action: 'create',
  controller: 'buildconfiguration',
  method: 'creategroup',
};

export const createBuildConfigurationGroupEpic = ajaxPostEpicFactory(
  CREATE_BUILD_CONFIGURATION_GROUP_API,
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CANCEL,
  (_, state) => createGroup(state.buildConfiguration.group),
);
