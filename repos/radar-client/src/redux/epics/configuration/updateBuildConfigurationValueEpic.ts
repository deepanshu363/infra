import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';

export const UPDATE_BUILD_CONFIGURATION_VALUE_API: Api = {
  action: 'update',
  controller: 'buildconfiguration',
  method: 'updatevalue',
};

export const updateBuildConfigurationValueEpic = ajaxPostEpicFactory(
  UPDATE_BUILD_CONFIGURATION_VALUE_API,
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  CANCEL,
  (_, state) => state.buildConfiguration.value,
);
