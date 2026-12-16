import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';
import {
  createBuildConfigurationGroupEpic,
  CREATE_BUILD_CONFIGURATION_GROUP_API,
} from './createBuildConfigurationGroupEpic';

ajaxPostEpicTester(
  { createBuildConfigurationGroupEpic },
  CREATE_BUILD_CONFIGURATION_GROUP_API,
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CANCEL,
  [
    {
      mapped: { Name: 'DUMMY', NewName: 'DUMMY' },
      state: { buildConfiguration: { group: { NewName: 'DUMMY' } } },
    },
  ],
);
