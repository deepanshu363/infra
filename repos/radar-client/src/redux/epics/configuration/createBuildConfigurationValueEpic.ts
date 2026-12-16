import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';
import { createValue } from '../../slices/configuration/helpers';

export const CREATE_BUILD_CONFIGURATION_VALUE_API: Api = {
  action: 'create',
  controller: 'buildconfiguration',
  method: 'createvalue',
};

export const createBuildConfigurationValueEpic = ajaxPostEpicFactory(
  CREATE_BUILD_CONFIGURATION_VALUE_API,
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  CANCEL,
  (_, state) => createValue(state.buildConfiguration.value),
);
