import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
} from '../../slices/configuration';

export const fetchBuildConfigurationValuesEpic = ajaxGetEpicFactory(
  'BuildConfiguration/GetValues',
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
);
