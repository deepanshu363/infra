import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
} from '../../slices/configuration';
import { fetchBuildConfigurationValuesEpic } from './fetchBuildConfigurationValuesEpic';

ajaxGetEpicTester(
  { fetchBuildConfigurationValuesEpic },
  'BuildConfiguration/GetValues',
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
);
