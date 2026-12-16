import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';
import {
  createBuildConfigurationValueEpic,
  CREATE_BUILD_CONFIGURATION_VALUE_API,
} from './createBuildConfigurationValueEpic';

ajaxPostEpicTester(
  { createBuildConfigurationValueEpic },
  CREATE_BUILD_CONFIGURATION_VALUE_API,
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  CANCEL,
  [
    {
      mapped: { Key: 'DUMMY', NewKey: 'DUMMY' },
      state: { buildConfiguration: { value: { NewKey: 'DUMMY' } } },
    },
  ],
);
