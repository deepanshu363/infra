import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';
import {
  updateBuildConfigurationValueEpic,
  UPDATE_BUILD_CONFIGURATION_VALUE_API,
} from './updateBuildConfigurationValueEpic';

ajaxPostEpicTester(
  { updateBuildConfigurationValueEpic },
  UPDATE_BUILD_CONFIGURATION_VALUE_API,
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  CANCEL,
  [
    {
      mapped: 'DUMMY',
      state: { buildConfiguration: { value: 'DUMMY' } },
    },
  ],
);
