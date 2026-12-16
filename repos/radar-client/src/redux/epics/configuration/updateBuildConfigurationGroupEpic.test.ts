import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';
import {
  updateBuildConfigurationGroupEpic,
  UPDATE_BUILD_CONFIGURATION_GROUP_API,
} from './updateBuildConfigurationGroupEpic';

ajaxPostEpicTester(
  { updateBuildConfigurationGroupEpic },
  UPDATE_BUILD_CONFIGURATION_GROUP_API,
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CANCEL,
  [
    {
      mapped: 'DUMMY',
      state: { buildConfiguration: { group: 'DUMMY' } },
    },
  ],
);
