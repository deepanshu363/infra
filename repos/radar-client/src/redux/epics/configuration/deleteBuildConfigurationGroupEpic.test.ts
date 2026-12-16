import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
} from '../../slices/configuration';
import {
  deleteBuildConfigurationGroupEpic,
  DELETE_BUILD_CONFIGURATION_GROUP_API,
} from './deleteBuildConfigurationGroupEpic';

ajaxPostEpicTester(
  { deleteBuildConfigurationGroupEpic },
  DELETE_BUILD_CONFIGURATION_GROUP_API,
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
);
