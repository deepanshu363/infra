import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
} from '../../slices/configuration';
import {
  addBuildConfigurationValueToGroupEpic,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API,
} from './addBuildConfigurationValueToGroupEpic';

ajaxPostEpicTester(
  { addBuildConfigurationValueToGroupEpic },
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
);
