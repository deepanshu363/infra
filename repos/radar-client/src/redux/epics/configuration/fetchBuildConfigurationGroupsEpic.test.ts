import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
} from '../../slices/configuration';
import { fetchBuildConfigurationGroupsEpic } from './fetchBuildConfigurationGroupsEpic';

ajaxGetEpicTester(
  { fetchBuildConfigurationGroupsEpic },
  'BuildConfiguration/GetGroups',
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
);
