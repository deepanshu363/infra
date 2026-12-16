import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
} from '../../slices/configuration';
import {
  deleteBuildConfigurationValueEpic,
  DELETE_BUILD_CONFIGURATION_VALUE_API,
} from './deleteBuildConfigurationValueEpic';

ajaxPostEpicTester(
  { deleteBuildConfigurationValueEpic },
  DELETE_BUILD_CONFIGURATION_VALUE_API,
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
);
