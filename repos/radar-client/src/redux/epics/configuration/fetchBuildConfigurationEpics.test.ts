import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { fetchBuildConfigurationEpics } from './fetchBuildConfigurationEpics';
import {
  FETCH_BUILD_CONFIGURATION,
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_VALUES,
} from '../../slices/configuration';

let index = 0;
epicTester({ fetchBuildConfigurationEpic: fetchBuildConfigurationEpics[index++] }, [
  createSimpleMapTest({ FETCH_BUILD_CONFIGURATION }, { FETCH_BUILD_CONFIGURATION_VALUES }),
]);
epicTester({ fetchBuildConfigurationEpic: fetchBuildConfigurationEpics[index++] }, [
  createSimpleMapTest({ FETCH_BUILD_CONFIGURATION }, { FETCH_BUILD_CONFIGURATION_GROUPS }),
]);
