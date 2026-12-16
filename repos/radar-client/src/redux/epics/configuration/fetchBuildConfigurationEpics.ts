import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  FETCH_BUILD_CONFIGURATION,
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_VALUES,
} from '../../slices/configuration';

export const fetchBuildConfigurationEpics = [
  mapActionsWithoutPayloads(FETCH_BUILD_CONFIGURATION, FETCH_BUILD_CONFIGURATION_VALUES),
  mapActionsWithoutPayloads(FETCH_BUILD_CONFIGURATION, FETCH_BUILD_CONFIGURATION_GROUPS),
];
