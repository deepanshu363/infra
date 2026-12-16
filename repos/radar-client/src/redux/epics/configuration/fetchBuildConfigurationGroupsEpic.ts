import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
} from '../../slices/configuration';

export const fetchBuildConfigurationGroupsEpic = ajaxGetEpicFactory(
  'BuildConfiguration/GetGroups',
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
);
